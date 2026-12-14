package ca.cairn.carhms.infrastructure

import ca.cairn.carhms.application.services.*
import ca.cairn.carhms.application.usecases.implementation.DemoControl
import ca.cairn.carhms.domain.*
import ca.cairn.carhms.domain.members.MemberRepository
import ca.cairn.carhms.domain.notifications.Notification
import ca.cairn.carhms.domain.planning.HikeRepository
import ca.cairn.carhms.domain.trails.*
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import java.net.URI
import java.net.http.*
import java.time.*
import java.util.concurrent.atomic.AtomicLong

class RuntimeState(private val demoEnabled: Boolean): Clock(),DemoControl {
    private val advanceSeconds=AtomicLong(0)
    @Volatile var offline=false
    @Volatile var weatherState="Pas encore sollicitée"
    @Volatile var ccnState="Cache CCN local"
    override fun getZone()=ZoneId.of("America/Toronto")
    override fun withZone(zone: ZoneId)=this
    override fun instant(): Instant=Instant.now().plusSeconds(advanceSeconds.get())
    override fun advance(hours: Long){ensure(demoEnabled,"DEMO_DISABLED");advanceSeconds.addAndGet(hours*3600)}
    override fun weatherOffline(offline: Boolean){ensure(demoEnabled,"DEMO_DISABLED");this.offline=offline}
    override fun status(): Map<String,Any?> = mapOf("now" to instant(),"zone" to zone.id,"demoEnabled" to demoEnabled,"advancedHours" to advanceSeconds.get()/3600,"weatherOffline" to offline,"weather" to weatherState,"ccn" to ccnState)
}
class OpenMeteoWeather(private val mapper: ObjectMapper,private val runtime: RuntimeState,private val baseUrl: String): WeatherService {
    private val client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build()
    override fun forecast(meetingPoint: String,date: Instant): String? {
        return try {
            val p=meetingPoint.split(',');if(p.size!=2)return null
            val lat=p[0].toDouble();val lon=p[1].toDouble();val day=date.atZone(runtime.zone).toLocalDate()
            val base=if(runtime.offline)"http://127.0.0.1:9/unavailable" else baseUrl
            val uri=URI.create("$base?latitude=$lat&longitude=$lon&daily=weather_code&start_date=$day&end_date=$day&timezone=America%2FToronto")
            val response=client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(2)).GET().build(),HttpResponse.BodyHandlers.ofString())
            check(response.statusCode()==200)
            val code=mapper.readTree(response.body()).path("daily").path("weather_code").firstOrNull()?.asInt() ?: return null
            runtime.weatherState="Prévision reçue pour $day"
            when(code){in 71..77,85,86->"SNOW";in 51..67,80,81,82,95,96,99->"RAIN";else->null}
        }catch(_: Exception){runtime.weatherState="Indisponible : rappel sans avertissement";null}
    }
}
class SmtpEmail(private val mail: JavaMailSender,private val members: MemberRepository,private val hikes: HikeRepository): EmailService {
    @Volatile private var retryAfter=Instant.EPOCH
    override fun send(notification: Notification): Boolean {
        if(Instant.now().isBefore(retryAfter))return false
        return try {
        val member=members.get(notification.memberId) ?: return false
        val hike=hikes.get(notification.hikeId)
        val message=SimpleMailMessage();message.setFrom("club@cairn.local");message.setTo(member.email)
        message.setSubject("Cairn - ${notification.kind} - ${hike?.details?.title ?: "Randonnée"}")
        message.text="Bonjour ${member.profile.name},\n\n${notification.body}\n\n${hike?.details?.title ?: ""}\nDébut : ${hike?.details?.startsAt}\nSentier : ${hike?.trail?.name}\nRassemblement : ${hike?.details?.meetingPoint?.let { "${it.latitude}, ${it.longitude}" } ?: hike?.trail?.meetingPoint}\n\nClub Cairn"
        mail.send(message);true
    }catch(_: Exception){retryAfter=Instant.now().plusSeconds(30);false} }
}
class CcnCatalog(private val mapper: ObjectMapper,private val trails: JdbcTrails,private val tx: Transactions,private val runtime: RuntimeState) {
    fun bootstrap() {
        if(trails.all().isEmpty()) {
            val data=javaClass.getResourceAsStream("/data/ccn-trails.geojson")!!.use { mapper.readTree(it) }
            importData(data);runtime.ccnState="Réplication CCN du 14 décembre 2026, ${trails.all().size} segments"
        }
    }
    fun refresh(): Int = try {
        val where="HIKING%3D%27Y%27%20AND%20OWNER%3D3%20AND%20SEASON%20LIKE%20%27Year-Round%25%27%20AND%20DIFFICULTY%3D%27Easy%20%2F%20Facile%27%20AND%20TRAIL_NAME%20IS%20NOT%20NULL"
        val uri=URI.create("https://services2.arcgis.com/WLyMuW006nKOfa5Z/arcgis/rest/services/NCC_Paths_and_Trails/FeatureServer/1/query?where=$where&outFields=*&outSR=4326&resultRecordCount=8&f=geojson")
        val c=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build()
        val response=c.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3)).GET().build(),HttpResponse.BodyHandlers.ofString())
        check(response.statusCode()==200);importData(mapper.readTree(response.body()));runtime.ccnState="Synchronisation CCN réussie";trails.all().size
    }catch(_: Exception){runtime.ccnState="CCN indisponible : réplication locale conservée";trails.all().size}
    private fun importData(root: com.fasterxml.jackson.databind.JsonNode) { tx.atomic {
        val features=root.path("features");ensure(features.isArray,"INVALID_CCN_RESPONSE")
        for(f in features) {
            val p=f.path("properties");if(p.path("HIKING").asText()!="Y")continue
            val geometry=f.path("geometry");val raw=geometry.path("coordinates")
            val lines=if(geometry.path("type").asText()=="LineString")listOf(raw) else raw.toList()
            val points=lines.map { line->line.map { GeoPoint(it[1].asDouble(),it[0].asDouble()) } }.filter { it.isNotEmpty() }
            if(points.isEmpty())continue
            val id=p.path("OBJECTID").asText();val name=p.path("TRAIL_NAME_FR").asText().ifBlank { p.path("TRAIL_NAME").asText() }
            val difficulty=when(p.path("DIFFICULTY").asText()){"Easy / Facile"->1;"Difficult / Difficile"->3;"Most Difficult / Très difficile"->4;else->continue}
            val allYear=p.path("SEASON").asText().startsWith("Year-Round")
            trails.save(Trail("CCN-$id","$name (segment $id)",difficulty,true,"Départ du segment CCN $id",runtime.instant(),"NCR",allYear,null,points))
        }
    } }
}

package ca.cairn.carhms.contracts.steps
import ca.cairn.carhms.application.dtos.*
import ca.cairn.carhms.application.dtos.queries.*
import ca.cairn.carhms.domain.*
import ca.cairn.carhms.domain.identity.*
import ca.cairn.carhms.domain.members.*
import ca.cairn.carhms.domain.planning.*
import ca.cairn.carhms.domain.trails.*
import ca.cairn.carhms.domain.registration.*
import ca.cairn.carhms.domain.notifications.*
import io.cucumber.java.Before
import io.cucumber.java.fr.*
import io.cucumber.datatable.DataTable
import org.junit.jupiter.api.Assertions.*
import java.time.*
import java.util.UUID
import java.util.concurrent.*

class ContractSteps {
    private lateinit var w: ContractWorld
    private val config=linkedMapOf<String,String>()
    private var error: String?=null;private var result: Any?=null;private var initial="";private val request=UUID.randomUUID()
    private var initialEvents=0;private var initialHikes=0;private var initialMembers=0
    @Before fun reset(){w=ContractWorld();w.base();config.clear();error=null;result=null}
    private fun value(key: String,default: String)=config[key] ?: default
    private fun int(key: String,default: Int)=value(key,default.toString()).toInt()
    private fun bool(key: String,default: Boolean)=value(key,default.toString()).toBooleanStrict()
    @Etantdonné("le contexte métier suivant")
    fun context(table: DataTable) {
        table.cells().forEach { row -> config[row[0]]=row[1] ?: "" }
        w.actor=Principal(if(value("role","HIKER") in setOf("VISITOR","SYSTEM")) null else if(value("role","HIKER")=="ORGANIZER") w.organizerId else w.memberId,
            when(value("role","HIKER")){"ORGANIZER"->Role.HIKER;else->Role.valueOf(value("role","HIKER"))})
        val m=w.memberStore.getValue(w.memberId);m.membership=Membership.valueOf(value("membership","ACTIVE"));m.profile=w.profile(int("skill",2));m.version=int("memberVersion",0).toLong()
        if(bool("existingMinor",false)) m.profile=w.profile(birth=LocalDate.of(2010,1,1))
        val chef=w.memberStore.getValue(w.organizerId);chef.membership=Membership.valueOf(value("chefMembership","ACTIVE"))
        chef.certification=if(bool("noCertificate",false)) null else Certification("CHEF",LocalDate.parse(value("issued","2026-01-01")),LocalDate.parse(value("expires","2027-12-31")),int("chefLevel",4))
        val trail=w.trailStore.getValue("CCN-1").copy(difficulty=int("difficulty",2),permitted=bool("permitted",true),region=value("region","NCR"),allYear=bool("allYear",true),
            season=if(bool("seasonKnown",false)) Season(MonthDay.of(6,1),MonthDay.of(8,31)) else null)
        w.trailStore["CCN-1"]=trail;if(!bool("cache",true))w.trailStore.clear()
        val start=w.instant.plusSeconds(int("startOffset",172800).toLong())
        val deadline=w.instant.plusSeconds(int("deadlineOffset",86400).toLong())
        val h=w.hikeStore.getValue(w.hikeId).copy(trail=trail,details=HikeDetails("Randonnée A","Description",start,120,deadline,int("capacity",2)),status=HikeStatus.valueOf(value("status","OPEN")))
        w.hikeStore[w.hikeId]=h
        for(i in 1..int("confirmed",0)) addRegistration(if(i==1 && bool("ownConfirmed",false)) w.memberId else UUID.randomUUID(),RegistrationStatus.CONFIRMED)
        for(i in 1..int("waiting",0)) addRegistration(if(i==1 && bool("ownWaiting",false)) w.memberId else UUID.randomUUID(),RegistrationStatus.WAITLISTED)
        if(bool("ownCancelled",false))addRegistration(w.memberId,RegistrationStatus.CANCELLED)
        if(bool("firstWaitingInactive",false)) w.memberStore.getValue(h.registrations.first { it.status == RegistrationStatus.WAITLISTED }.memberId).membership=Membership.SUSPENDED
        if(bool("duplicateEmail",false)) w.memberStore[UUID.randomUUID()]=Member(UUID.randomUUID(),"new@example.org",w.profile())
        w.invitationStore["INV-1"]=Invitation("INV-1",if(bool("expiredInvitation",false)) w.instant else null,bool("consumedInvitation",false))
        w.mailAvailable=bool("mail",true);w.forecast=value("weather","NONE").takeUnless { it=="NONE" };w.weatherFails=bool("weatherFails",false);w.failPublish=bool("failPublish",false)
        if(bool("multipleHikes",false)) {
            val other=h.copy(id=UUID.randomUUID(),details=h.details.copy(title="B",startsAt=h.details.startsAt.minusSeconds(3600)),registrations=mutableListOf(),transitions=mutableListOf())
            w.hikeStore[other.id]=other
            val cancelled=h.copy(id=UUID.randomUUID(),status=HikeStatus.CANCELLED,registrations=mutableListOf(),transitions=mutableListOf())
            w.hikeStore[cancelled.id]=cancelled
        }
        initial=w.snapshot();initialEvents=w.eventStore.size;initialHikes=w.hikeStore.size;initialMembers=w.memberStore.size
    }
    private fun addRegistration(member: UUID,status: RegistrationStatus) {
        w.memberStore.putIfAbsent(member,Member(member,"$member@example.org",w.profile()))
        val h=w.hikeStore.getValue(w.hikeId);h.registrations.add(Registration(UUID.randomUUID(),member,w.instant.minusSeconds(100),(h.registrations.size+1).toLong(),status))
    }
    private fun profileQuery(): ProfileQuery {
        val today=w.instant.atZone(ZoneId.of("America/Toronto")).toLocalDate()
        val birth=if(bool("futureBirth",false))today.plusDays(1) else today.minusYears(int("age",30).toLong())
        return ProfileQuery("Nom",value("phone","6135550111"),"Ottawa",birth,EmergencyContactQuery("Urgence",value("emergencyPhone","6135550199")),SkillLevel.entries[int("skill",2)-1])
    }
    private fun waiver()=WaiverAcceptanceQuery("v1",bool("waiver",true),if(bool("guardian",false))"Tuteur" else null,bool("guardian",false))
    private fun invoke(command: String): Any? {
        val h=w.hikeStore.getValue(w.hikeId)
        return when(command) {
            "browse"->w.app.browseHikes(BrowseHikesQuery(trailName=config["search"],includeFull=bool("includeFull",false),difficulty=config["filterDifficulty"]?.let { TrailDifficulty.entries[it.toInt()-1] }))
            "register"->w.app.registerHiker(RegisterHikerQuery(request,value("invitation","INV-1"),value("email","new@example.org"),"Secret-not-logged",profileQuery(),waiver()))
            "create"->w.app.createHike(CreateHikeQuery(request,value("trail","CCN-1"),value("title","Titre"),"Description",h.details.startsAt,int("duration",120),h.details.deadline,int("capacity",2),config["meetingLatitude"]?.let { MeetingPointQuery(it.toDouble(),value("meetingLongitude","-75.7").toDouble()) }))
            "join"->w.app.signUpForHike(SignUpForHikeQuery(request,w.hikeId))
            "withdraw"->{ val r=h.registrations.find { it.memberId == w.memberId } ?: h.registrations.first();w.app.cancelSignUp(CancelSignUpQuery(request,r.id)) }
            "profile"->w.app.updateProfile(UpdateProfileQuery(request,int("expectedVersion",0).toLong(),profileQuery(),if(bool("provideWaiver",false))waiver() else null))
            "membership"->w.app.changeMembership(ChangeMembershipQuery(request,w.memberId,int("expectedVersion",0).toLong(),MembershipStatus.valueOf(value("newMembership","SUSPENDED"))))
            "certificate"->w.app.recordCertification(RecordCertificationQuery(request,w.memberId,int("expectedVersion",0).toLong(),value("number","C-100"),LocalDate.parse(value("newIssued","2026-01-01")),LocalDate.parse(value("newExpires","2026-12-31")),TrailDifficulty.entries[int("certificateLevel",3)-1]))
            "close"->w.app.closeHike(CloseHikeQuery(request,w.hikeId))
            "cancel"->w.app.cancelHike(CancelHikeQuery(request,w.hikeId,value("reason","Fermeture du sentier")))
            "remind"->w.app.sendHikeReminder(SendHikeReminderQuery(request,w.hikeId))
            else->error("Unknown command: $command")
        }
    }
    @Quand("la commande {string} est exécutée") fun execute(command: String) {
        try { result=invoke(command); if(bool("replay",false)) { val again=invoke(command);assertEquals(result,again) };if(bool("deliver",false))w.app.deliverPending() }
        catch(t: DomainViolation){error=t.code}
    }
    @Quand("le même identifiant de requête est réutilisé avec un contenu différent") fun conflictingReplay() {
        val first=invoke("create");result=first
        val before=w.snapshot();config["title"]="Autre titre"
        try {invoke("create");fail("A changed payload must be refused")}catch(t: DomainViolation){error=t.code}
        assertEquals(before,w.snapshot())
    }
    @Quand("deux membres demandent simultanément la dernière place") fun concurrentJoin() {
        val ids=listOf(w.memberId,UUID.randomUUID());w.memberStore[ids[1]]=Member(ids[1],"other@example.org",w.profile())
        val pool=Executors.newFixedThreadPool(2);val barrier=CyclicBarrier(2)
        try { val futures=ids.map { id->pool.submit<UUID> { w.actor=Principal(id,Role.HIKER);barrier.await(5,TimeUnit.SECONDS);w.app.signUpForHike(SignUpForHikeQuery(UUID.randomUUID(),w.hikeId)) } };futures.forEach { it.get(10,TimeUnit.SECONDS) } }
        finally { pool.shutdownNow() }
    }
    @Quand("deux confirmations annulent simultanément leur inscription") fun concurrentWithdraw() {
        val registrations=w.hikeStore.getValue(w.hikeId).registrations.filter { it.status==RegistrationStatus.CONFIRMED }
        val pool=Executors.newFixedThreadPool(2);val barrier=CyclicBarrier(2)
        try { val futures=registrations.map { r->pool.submit { w.actor=Principal(r.memberId,Role.HIKER);barrier.await(5,TimeUnit.SECONDS);w.app.cancelSignUp(CancelSignUpQuery(UUID.randomUUID(),r.id)) } };futures.forEach { it.get(10,TimeUnit.SECONDS) } }
        finally { pool.shutdownNow() }
    }
    @Quand("deux visiteurs utilisent simultanément la même invitation") fun concurrentRegister() {
        w.actor=Principal(null,Role.VISITOR)
        val pool=Executors.newFixedThreadPool(2);val barrier=CyclicBarrier(2)
        try { val futures=(1..2).map { n->pool.submit<Boolean> { w.actor=Principal(null,Role.VISITOR);barrier.await(5,TimeUnit.SECONDS)
            try {w.app.registerHiker(RegisterHikerQuery(UUID.randomUUID(),"INV-1","new$n@example.org","secret",profileQuery(),waiver()));true}catch(e: DomainViolation){false} } };assertEquals(1,futures.count { it.get(10,TimeUnit.SECONDS) }) }
        finally { pool.shutdownNow() }
    }
    @Quand("la messagerie revient et les notifications sont reprises") fun retryEmail(){w.mailAvailable=true;w.app.deliverPending();w.app.deliverPending()}
    @Quand("la randonnée est annulée avant la remise du rappel") fun cancelReminder(){w.actor=Principal(w.organizerId,Role.HIKER);w.app.cancelHike(CancelHikeQuery(UUID.randomUUID(),w.hikeId,"Annulation"));w.mailAvailable=true;w.app.deliverPending()}
    @Alors("les observations métier sont") fun observations(table: DataTable) {
        val h=w.hikeStore.getValue(w.hikeId)
        for((key,expected) in table.asMap(String::class.java,String::class.java)) when(key) {
            "error"->assertEquals(expected.takeUnless { it=="NONE" },error)
            "unchanged"->assertEquals(initial,w.snapshot())
            "status"->assertEquals(expected,h.status.name)
            "confirmed"->assertEquals(expected.toInt(),h.confirmed)
            "waitingPosition"->assertTrue(w.notificationStore.values.any { it.memberId==w.memberId && it.body=="WAITLISTED position=$expected" })
            "waiting"->assertEquals(expected.toInt(),h.registrations.count { it.status==RegistrationStatus.WAITLISTED })
            "cancelled"->assertEquals(expected.toInt(),h.registrations.count { it.status==RegistrationStatus.CANCELLED })
            "membersAdded"->assertEquals(expected.toInt(),w.memberStore.size-initialMembers)
            "hikesAdded"->assertEquals(expected.toInt(),w.hikeStore.size-initialHikes)
            "invitationConsumed"->assertEquals(expected.toBoolean(),w.invitationStore.getValue("INV-1").consumed)
            "events"->assertEquals(expected.toInt(),w.eventStore.size-initialEvents)
            "eventKind"->assertTrue(w.eventStore.any { it.kind == expected })
            "notifications"->assertEquals(expected.toInt(),w.notificationStore.size)
            "reminders"->assertEquals(expected.toInt(),w.notificationStore.values.count { it.kind=="REMINDER" })
            "pending"->assertEquals(expected.toInt(),w.notificationStore.values.count { it.delivery==Delivery.PENDING })
            "sent"->assertEquals(expected.toInt(),w.sent.size)
            "remindersSent"->assertEquals(expected.toInt(),w.sent.count { it.kind=="REMINDER" })
            "warning"->assertEquals(expected.toBoolean(),w.notificationStore.values.any { it.body.contains("Warning:") })
            "reminderContents"->{val body=w.notificationStore.values.first { it.kind=="REMINDER" }.body;assertTrue(body.contains(h.details.startsAt.toString())&&body.contains(h.trail.name)&&body.contains(h.trail.meetingPoint))}
            "memberVersion"->assertEquals(expected.toLong(),w.memberStore.getValue(w.memberId).version)
            "membership"->assertEquals(expected,w.memberStore.getValue(w.memberId).membership.name)
            "certificate"->assertEquals(expected,w.memberStore.getValue(w.memberId).certification?.number)
            "guardianProof"->assertTrue(w.memberStore.getValue(w.memberId).waivers.last().waiver.guardianAccepted)
            "resultSize"->assertEquals(expected.toInt(),(result as List<*>).size)
            "levelCompatible"->assertEquals(expected.toBoolean(),(result as List<*>).map { it as HikeSummary }.first().levelCompatible)
            "membershipAllows"->assertEquals(expected.toBoolean(),(result as List<*>).map { it as HikeSummary }.first().membershipAllowsSignUp)
            "remaining"->assertEquals(expected.toInt(),(result as List<*>).map { it as HikeSummary }.first().remainingPlaces)
            "noPrivateData"->{val resultText=result.toString();assertFalse(resultText.contains("@example.org"));assertFalse(resultText.contains("613555"))}
            "resultTitles"->assertEquals(expected.split(","),(result as List<*>).map { (it as HikeSummary).title })
            "chronological"->{val summaries=(result as List<*>).map { it as HikeSummary };assertEquals(summaries.map { it.startsAt }.sorted(),summaries.map { it.startsAt })}
            "auditActor"->assertEquals(if(expected=="SYSTEM")"SYSTEM" else w.actor.auditId,h.transitions.last().actor)
            "factoryMember"->assertEquals(expected.toInt(),w.createdMembers)
            "createdMeetingLatitude"->assertEquals(expected.toDouble(),w.planning.get(result as UUID).details.meetingPoint!!.latitude)
            "createdMeetingLongitude"->assertEquals(expected.toDouble(),w.planning.get(result as UUID).details.meetingPoint!!.longitude)
            "factoryHike"->assertEquals(expected.toInt(),w.createdHikes)
            "passwordProtected"->assertTrue(w.accountStore.values.all { !it.passwordHash.contains("Secret-not-logged") })
            "fifo"->{val active=h.registrations.filter { it.status==RegistrationStatus.CONFIRMED };assertTrue(active.any { it.sequence==expected.toLong() })}
            "noDuplicateMessages"->assertEquals(w.sent.map { it.key }.toSet().size,w.sent.size)
            else->error("Unknown assertion: $key")
        }
    }
}

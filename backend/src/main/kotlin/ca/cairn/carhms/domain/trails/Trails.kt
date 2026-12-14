package ca.cairn.carhms.domain.trails
import ca.cairn.carhms.domain.*
import java.time.*

data class Season(val from: MonthDay, val through: MonthDay) {
    fun contains(date: LocalDate): Boolean { val d=MonthDay.from(date);return if(from <= through) d in from..through else d >= from || d <= through }
}
data class GeoPoint(val latitude: Double,val longitude: Double) {
    init { ensure(latitude.isFinite() && longitude.isFinite() && latitude in -90.0..90.0 && longitude in -180.0..180.0,"INVALID_MEETING_POINT") }
}
data class Trail(val ccnId: String, val name: String, val difficulty: Int, val permitted: Boolean, val meetingPoint: String,
    val asOf: Instant, val region: String = "NCR", val allYear: Boolean = true, val season: Season? = null, val geometry: List<List<GeoPoint>> = emptyList()) {
    init { ensure(ccnId.isNotBlank() && difficulty in 1..4,"INVALID_TRAIL") }
    fun permits(date: LocalDate) = region == "NCR" && permitted && (allYear || season?.contains(date) == true)
}
interface TrailRepository { fun get(ccnId: String): Trail?; fun all(): List<Trail> = emptyList() }
class TrailsFacade(private val repository: TrailRepository) {
    fun all() = repository.all()
    fun get(id: String) = repository.get(id) ?: throw DomainViolation("TRAIL_UNAVAILABLE")
}

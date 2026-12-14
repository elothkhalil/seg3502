package ca.cairn.carhms.domain.planning
import ca.cairn.carhms.domain.*
import ca.cairn.carhms.domain.members.Member
import ca.cairn.carhms.domain.registration.*
import ca.cairn.carhms.domain.trails.Trail
import java.time.*
import java.util.UUID

enum class HikeStatus { OPEN, FULL, CLOSED, CANCELLED, FINISHED }
data class HikeDetails(val title: String,val description: String,val startsAt: Instant,val durationMinutes: Int,val deadline: Instant,val capacity: Int,val meetingPoint: ca.cairn.carhms.domain.trails.GeoPoint? = null) {
    fun validate(now: Instant) {
        ensure(title.isNotBlank() && description.isNotBlank() && durationMinutes > 0 && capacity > 0,"INVALID_HIKE")
        ensure(now < deadline && deadline < startsAt && !deadline.isBefore(startsAt.minus(Duration.ofDays(14))),"INVALID_DATES")
    }
}
data class Transition(val before: HikeStatus?,val after: HikeStatus,val actor: String,val at: Instant,val cause: String)
data class Hike(val id: UUID,val organizerId: UUID,val trail: Trail,val details: HikeDetails,var status: HikeStatus = HikeStatus.OPEN,
    val registrations: MutableList<Registration> = mutableListOf(),val transitions: MutableList<Transition> = mutableListOf(),var finishedReservations: Int? = null) {
    val confirmed: Int get() = registrations.count { it.status == RegistrationStatus.CONFIRMED }
    fun transition(next: HikeStatus,actor: String,at: Instant,cause: String) {
        if(next != status) { transitions.add(Transition(status,next,actor,at,cause));status=next }
    }
    fun available(now: Instant) { ensure(now < details.deadline && status in setOf(HikeStatus.OPEN,HikeStatus.FULL),"REGISTRATION_CLOSED") }
    fun enqueue(member: Member,now: Instant,factory: RegistrationFactory,actor: String): Registration {
        available(now);ensure(member.eligible(trail.difficulty),"INELIGIBLE")
        val old=registrations.find { it.memberId == member.id };ensure(old == null || old.status == RegistrationStatus.CANCELLED,"DUPLICATE_REGISTRATION")
        val next=if(confirmed < details.capacity) RegistrationStatus.CONFIRMED else RegistrationStatus.WAITLISTED
        val sequence=(registrations.maxOfOrNull { it.sequence } ?: 0L)+1
        val value=old?.also { it.status=next;it.requestedAt=now;it.sequence=sequence;it.cancelledReason=null }
            ?: factory.create(member.id,now,sequence,next).also { registrations.add(it) }
        if(confirmed == details.capacity) transition(HikeStatus.FULL,actor,now,"CAPACITY")
        return value
    }
    fun withdraw(id: UUID,memberId: UUID,actor: String,now: Instant,eligible: (UUID)->Boolean): List<Registration> {
        available(now);val registration=registrations.find { it.id == id } ?: throw DomainViolation("REGISTRATION_NOT_FOUND")
        ensure(registration.memberId == memberId,"FORBIDDEN");ensure(registration.status != RegistrationStatus.CANCELLED,"ALREADY_CANCELLED")
        val freed=registration.status == RegistrationStatus.CONFIRMED;registration.cancel("WITHDRAWAL")
        val changed=mutableListOf(registration)
        if(freed) for(waiting in registrations.filter { it.status == RegistrationStatus.WAITLISTED }.sortedWith(compareBy({it.requestedAt},{it.sequence}))) {
            if(!eligible(waiting.memberId)) { waiting.cancel("INELIGIBLE");changed.add(waiting);continue }
            waiting.status=RegistrationStatus.CONFIRMED;changed.add(waiting);break
        }
        if(confirmed < details.capacity) transition(HikeStatus.OPEN,actor,now,"PLACE_RELEASED")
        return changed
    }
    fun close(now: Instant) {
        if(status in setOf(HikeStatus.CLOSED,HikeStatus.CANCELLED,HikeStatus.FINISHED)) return
        ensure(now >= details.deadline,"TOO_EARLY");transition(HikeStatus.CLOSED,"SYSTEM",now,"DEADLINE")
    }
    fun cancel(actor: String,now: Instant,reason: String): List<Registration> {
        if(status == HikeStatus.CANCELLED) return emptyList()
        ensure(now < details.startsAt && status != HikeStatus.FINISHED,"ALREADY_STARTED");ensure(reason.isNotBlank(),"REASON_REQUIRED")
        val active=registrations.filter { it.status != RegistrationStatus.CANCELLED };active.forEach { it.cancel(reason) }
        transition(HikeStatus.CANCELLED,actor,now,reason);return active
    }
    fun finish(now: Instant) {
        ensure(now >= details.startsAt,"TOO_EARLY")
        if(status !in setOf(HikeStatus.CANCELLED,HikeStatus.FINISHED)) { close(now);finishedReservations=confirmed;transition(HikeStatus.FINISHED,"SYSTEM",now,"START_PASSED") }
    }
}
interface HikeRepository { fun get(id: UUID): Hike?; fun all(): List<Hike>; fun save(hike: Hike) }
fun interface HikeFactory { fun create(organizerId: UUID,trail: Trail,details: HikeDetails): Hike }
class PlanningFacade(private val repository: HikeRepository,private val factory: HikeFactory) {
    fun get(id: UUID) = repository.get(id) ?: throw DomainViolation("HIKE_NOT_FOUND")
    fun all() = repository.all()
    fun save(hike: Hike) = repository.save(hike)
    fun create(organizer: Member,trail: Trail,details: HikeDetails,now: Instant): Hike {
        details.validate(now);val date=details.startsAt.atZone(ZoneId.of("America/Toronto")).toLocalDate()
        ensure(trail.permits(date),"TRAIL_FORBIDDEN")
        ensure(organizer.membership == ca.cairn.carhms.domain.members.Membership.ACTIVE && organizer.certification?.permits(date,trail.difficulty) == true,"ORGANIZER_INELIGIBLE")
        val h=factory.create(organizer.id,trail,details);h.transitions.add(Transition(null,HikeStatus.OPEN,organizer.id.toString(),now,"CREATED"));save(h);return h
    }
}

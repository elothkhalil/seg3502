package ca.cairn.carhms.application.usecases.implementation

import ca.cairn.carhms.domain.*
import ca.cairn.carhms.domain.identity.*
import ca.cairn.carhms.domain.members.*
import ca.cairn.carhms.domain.planning.*
import ca.cairn.carhms.domain.registration.*
import ca.cairn.carhms.domain.notifications.*
import ca.cairn.carhms.domain.trails.*
import ca.cairn.carhms.domain.reporting.*
import ca.cairn.carhms.application.services.*
import java.time.*
import java.util.UUID

data class MeView(val id: UUID,val email: String,val role: String,val profile: MemberProfile,val membership: Membership,val version: Long,val certification: Certification?)
data class BookingView(val id: UUID,val hikeId: UUID,val title: String,val startsAt: Instant,val deadline: Instant,val status: RegistrationStatus,val position: Int?,val canCancel: Boolean)
data class ManagedHikeView(val id: UUID,val title: String,val startsAt: Instant,val deadline: Instant,val status: HikeStatus,val confirmed: Int,val waiting: Int,val capacity: Int)
interface SchedulingControl { fun runNow(): Map<String,Int> }
interface DemoControl { fun advance(hours: Long); fun weatherOffline(offline: Boolean); fun status(): Map<String,Any?> }
class ReadApplication(private val identity: IdentityFacade,private val members: MembersFacade,private val planning: PlanningFacade,
    private val trails: TrailsFacade,private val notifications: NotificationsFacade,private val reporting: ReportingFacade,
    private val transactions: Transactions,private val clock: Clock) {
    fun me(): MeView {val p=identity.principal();val m=members.get(identity.authenticated());return MeView(m.id,m.email,if(p.role==Role.ADMIN) "ADMIN" else if(m.certification != null) "ORGANIZER" else "HIKER",m.profile,m.membership,m.version,m.certification)}
    fun trails(): List<Trail> {identity.authenticated();return trails.all()}
    fun members(): List<Member> {identity.admin();return members.all()}
    fun mine(): List<BookingView> = transactions.atomic {
        val id=identity.authenticated();planning.all().flatMap { h->h.registrations.filter { it.memberId==id }.map { r->
            val waiting=h.registrations.filter { it.status==RegistrationStatus.WAITLISTED }.sortedWith(compareBy({it.requestedAt},{it.sequence}))
            BookingView(r.id,h.id,h.details.title,h.details.startsAt,h.details.deadline,r.status,if(r.status==RegistrationStatus.WAITLISTED) waiting.indexOfFirst { it.id==r.id }+1 else null,clock.instant()<h.details.deadline && r.status!=RegistrationStatus.CANCELLED && h.status in setOf(HikeStatus.OPEN,HikeStatus.FULL))
        } }.sortedBy { it.startsAt }
    }
    fun managed(): List<ManagedHikeView> {val id=identity.authenticated();return planning.all().filter { it.organizerId==id || identity.principal().role==Role.ADMIN }.map { ManagedHikeView(it.id,it.details.title,it.details.startsAt,it.details.deadline,it.status,it.confirmed,it.registrations.count { r->r.status==RegistrationStatus.WAITLISTED },it.details.capacity) }}
    fun usage(trail: String,from: LocalDate,to: LocalDate): TrailUsage {identity.admin();return reporting.usage(trail,from,to)}
    fun notifications(): List<Notification> {identity.admin();return notifications.all()}
}
class SystemApplication(private val identity: IdentityFacade,private val scheduling: SchedulingControl,private val demo: DemoControl) {
    fun runNow(): Map<String,Int> {identity.admin();return scheduling.runNow()}
    fun advance(hours: Long) {identity.admin();ensure(hours in 0..168,"INVALID_ADVANCE");demo.advance(hours)}
    fun weatherOffline(value: Boolean) {identity.admin();demo.weatherOffline(value)}
    fun status(): Map<String,Any?> {identity.admin();return demo.status()}
}

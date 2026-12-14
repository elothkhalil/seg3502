package ca.cairn.carhms.application.usecases.implementation
import ca.cairn.carhms.application.usecases.*
import ca.cairn.carhms.application.dtos.*
import ca.cairn.carhms.application.dtos.queries.*
import ca.cairn.carhms.application.services.*
import ca.cairn.carhms.domain.*
import ca.cairn.carhms.domain.identity.*
import ca.cairn.carhms.domain.members.*
import ca.cairn.carhms.domain.trails.*
import ca.cairn.carhms.domain.planning.*
import ca.cairn.carhms.domain.registration.*
import ca.cairn.carhms.domain.notifications.*
import java.time.*
import java.util.UUID

class CairnApplication(private val identity: IdentityFacade,private val members: MembersFacade,private val planning: PlanningFacade,
    private val trails: TrailsFacade,private val registrations: RegistrationFacade,private val notifications: NotificationsFacade,
    private val accounts: AccountRepository,private val accountFactory: AccountFactory,private val passwords: PasswordHasher,
    private val transactions: Transactions,private val requests: RequestLedger,private val events: EventPublisher,
    private val email: EmailService,private val weather: WeatherService,private val clock: Clock):
    BrowseHikes,RegisterHiker,CreateHike,SignUpForHike,CancelSignUp,UpdateHiker,CloseHike,CancelHike,SendHikeReminder {
    private fun now() = clock.instant()
    private fun event(kind: String,id: UUID,details: String = "") = events.publish(DomainEvent(kind,id.toString(),identity.principal().auditId,now(),details))
    private fun ProfileQuery.domain() = MemberProfile(name,phone,homeAddress,birthDate,EmergencyContact(emergencyContact.name,emergencyContact.phone),skillLevel.ordinal+1)
    private fun WaiverAcceptanceQuery.domain() = Waiver(version,accepted,guardianName,guardianAccepted)
    @Suppress("UNCHECKED_CAST")
    private fun <T> command(id: UUID,name: String,fingerprint: String,body: () -> T): T = transactions.atomic {
        val key="${identity.principal().auditId}:$name:$id"
        val prior=requests.get(key)
        if(prior != null) { ensure(prior.fingerprint == fingerprint,"REQUEST_CONFLICT");prior.result as T }
        else body().also { requests.save(key,RecordedRequest(fingerprint,it)) }
    }
    override fun browseHikes(query: BrowseHikesQuery): List<HikeSummary> = transactions.atomic {
        if(query.includeFull) identity.authenticated()
        val user=identity.principal().memberId?.let { members.get(it) }
        planning.all().filter { h ->
            h.status == HikeStatus.OPEN || (query.includeFull && h.status == HikeStatus.FULL)
        }.filter { now() < it.details.deadline }.filter { query.trailName == null || it.trail.name.contains(query.trailName,true) }
        .filter { query.date == null || it.details.startsAt.atZone(ZoneId.of("America/Toronto")).toLocalDate() == query.date }
        .filter { query.difficulty == null || it.trail.difficulty == query.difficulty.ordinal+1 }
        .sortedWith(compareBy({it.details.startsAt},{it.id})).map { h -> HikeSummary(h.id,h.details.title,h.details.description,h.trail.ccnId,h.trail.name,
            TrailDifficulty.entries[h.trail.difficulty-1],h.trail.meetingPoint,h.details.startsAt,h.details.durationMinutes,h.details.deadline,h.details.capacity,
            h.details.capacity-h.confirmed,members.get(h.organizerId).profile.name,h.status == HikeStatus.FULL,user?.let { h.trail.difficulty <= minOf(4,it.profile.skill+1) },
            user?.let { it.membership == Membership.ACTIVE },h.trail.asOf,(h.details.meetingPoint ?: h.trail.geometry.firstOrNull()?.firstOrNull())?.let { MeetingPointQuery(it.latitude,it.longitude) },h.trail.geometry.map { line -> line.map { MeetingPointQuery(it.latitude,it.longitude) } }) }
    }
    override fun registerHiker(query: RegisterHikerQuery): UUID {
        // Fingerprint hashes secrets; neither the request nor credentials are logged or persisted in clear text.
        val fp=java.security.MessageDigest.getInstance("SHA-256").digest(listOf(query.invitationCode,query.email,query.password,query.profile.toString(),query.waiver.toString()).joinToString("|").toByteArray()).joinToString("") { "%02x".format(it) }
        return command(query.requestId,"register",fp) {
            ensure(query.password.isNotBlank(),"PASSWORD_REQUIRED");val normalized=query.email.trim().lowercase()
            ensure(accounts.byEmail(normalized) == null,"DUPLICATE_EMAIL")
            val member=members.register(query.invitationCode,normalized,query.profile.domain(),query.waiver.domain(),now())
            val account=accountFactory.create(member.id,member.email,passwords.hash(query.password));accounts.save(account)
            event("MemberRegistered",member.id)
            events.publish(DomainEvent("InvitationConsumed",query.invitationCode,identity.principal().auditId,now()))
            event("AccountCreated",account.id);member.id
        }
    }
    override fun createHike(query: CreateHikeQuery): UUID = command(query.requestId,"create",query.toString()) {
        val organizer=members.get(identity.authenticated());val h=planning.create(organizer,trails.get(query.trailCcnId),HikeDetails(query.title,query.description,query.startsAt,query.durationMinutes,query.registrationDeadline,query.capacity,query.meetingPoint?.let { GeoPoint(it.latitude,it.longitude) }),now())
        event("HikeCreated",h.id);h.id
    }
    override fun signUpForHike(query: SignUpForHikeQuery): UUID = command(query.requestId,"join",query.toString()) {
        val member=members.get(identity.authenticated());val h=planning.get(query.hikeId);val old=h.status
        val r=registrations.join(h,member,now());event("RegistrationChanged",h.id,r.id.toString());if(old != h.status) event("HikeStatusChanged",h.id,h.status.name)
        val message=if(r.status == RegistrationStatus.WAITLISTED) {
            val position=h.registrations.filter { it.status == RegistrationStatus.WAITLISTED }.sortedWith(compareBy({it.requestedAt},{it.sequence})).indexOfFirst { it.id == r.id }+1
            "WAITLISTED position=$position"
        } else "CONFIRMED"
        queue(h,r,"SIGNUP",message);r.id
    }
    override fun cancelSignUp(query: CancelSignUpQuery) { command(query.requestId,"withdraw",query.toString()) {
        val member=identity.authenticated();val h=planning.all().find { it.registrations.any { r -> r.id == query.registrationId } } ?: throw DomainViolation("REGISTRATION_NOT_FOUND")
        val old=h.status;val changed=registrations.withdraw(h,query.registrationId,member,now())
        changed.forEach { r -> event("RegistrationChanged",h.id,"${r.id}:${r.status}");queue(h,r,if(r.status == RegistrationStatus.CONFIRMED) "PROMOTION" else "WITHDRAWAL",r.cancelledReason ?: "CONFIRMED") }
        if(old != h.status) event("HikeStatusChanged",h.id,h.status.name)
    };deliverPending() }
    override fun updateProfile(query: UpdateProfileQuery) { command(query.requestId,"profile",query.toString()) {
        val member=members.get(identity.authenticated());member.update(query.profile.domain(),query.expectedVersion,query.waiver?.domain(),now().atZone(ZoneId.of("America/Toronto")).toLocalDate(),now());members.save(member);event("ProfileUpdated",member.id)
    } }
    override fun changeMembership(query: ChangeMembershipQuery) { command(query.requestId,"membership",query.toString()) {
        identity.admin();val m=members.get(query.hikerId);m.change(Membership.valueOf(query.status.name),query.expectedVersion);members.save(m);event("MembershipChanged",m.id,m.membership.name)
    } }
    override fun recordCertification(query: RecordCertificationQuery) { command(query.requestId,"certificate",query.toString()) {
        identity.admin();val m=members.get(query.hikerId);m.certify(Certification(query.certificateNumber,query.issuedOn,query.expiresOn,query.organizerLevel.ordinal+1),query.expectedVersion);members.save(m);event("CertificationRecorded",m.id)
    } }
    override fun closeHike(query: CloseHikeQuery) { command(query.requestId,"close",query.toString()) {
        identity.system();val h=planning.get(query.hikeId);val old=h.status;h.close(now());planning.save(h);if(old != h.status) event("HikeStatusChanged",h.id,h.status.name)
    } }
    override fun cancelHike(query: CancelHikeQuery) { command(query.requestId,"cancel",query.toString()) {
        val actor=identity.authenticated();val h=planning.get(query.hikeId)
        ensure(actor == h.organizerId || identity.principal().role == Role.ADMIN,"FORBIDDEN")
        if(h.status != HikeStatus.CANCELLED) { val changed=h.cancel(actor.toString(),now(),query.reason);planning.save(h);event("HikeCancelled",h.id,query.reason)
            changed.forEach { r -> event("RegistrationChanged",h.id,"${r.id}:CANCELLED");queue(h,r,"CANCELLATION",query.reason) };notifications.suppressReminders(h.id).forEach { event("NotificationSuppressed",it.id) } }
    };deliverPending() }
    override fun sendHikeReminder(query: SendHikeReminderQuery) { identity.system();transactions.atomic {
        val h=planning.get(query.hikeId)
        if(h.status in setOf(HikeStatus.CANCELLED,HikeStatus.FINISHED) || now() < h.details.startsAt.minus(Duration.ofHours(24)) || now() >= h.details.startsAt) return@atomic
        val forecast=runCatching { weather.forecast((h.details.meetingPoint ?: h.trail.geometry.firstOrNull()?.firstOrNull())?.let { "${it.latitude},${it.longitude}" } ?: h.trail.meetingPoint,h.details.startsAt) }.getOrNull()
        val warning=if(forecast in setOf("RAIN","SNOW")) " Warning:$forecast" else ""
        h.registrations.filter { it.status == RegistrationStatus.CONFIRMED }.forEach { queue(h,it,"REMINDER","${h.details.startsAt} ${h.trail.name} ${h.trail.meetingPoint} ${h.details.meetingPoint?.let { "${it.latitude}, ${it.longitude}" } ?: ""}$warning") }
    };deliverPending() }
    private fun queue(h: Hike,r: Registration,kind: String,body: String) {
        val key=if(kind == "REMINDER") "${h.id}:${r.id}:$kind" else "${h.id}:${r.id}:$kind:${r.sequence}:${r.status}"
        val before=notifications.all().size;val value=notifications.queue(key,h.id,r.memberId,kind,body)
        if(before != notifications.all().size) event("NotificationQueued",value.id,kind)
    }
    fun deliverPending() { transactions.atomic {
        notifications.all().filter { it.delivery == Delivery.PENDING }.forEach { n ->
            val h=planning.get(n.hikeId)
            if(n.kind == "REMINDER" && (h.status in setOf(HikeStatus.CANCELLED,HikeStatus.FINISHED) || now() >= h.details.startsAt || h.registrations.none { it.memberId == n.memberId && it.status == RegistrationStatus.CONFIRMED })) {
                n.delivery=Delivery.SUPPRESSED;event("NotificationSuppressed",n.id)
            } else if(runCatching { email.send(n) }.getOrDefault(false)) { notifications.delivered(n,now());event("NotificationDelivered",n.id) }
        }
    } }
}

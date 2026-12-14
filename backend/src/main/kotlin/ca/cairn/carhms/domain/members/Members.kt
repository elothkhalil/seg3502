package ca.cairn.carhms.domain.members
import ca.cairn.carhms.domain.*
import java.time.*
import java.util.UUID

enum class Membership { ACTIVE, EXPIRED, SUSPENDED }
data class EmergencyContact(val name: String, val phone: String) { init { ensure(name.isNotBlank() && phone.isNotBlank(), "INVALID_CONTACT") } }
data class MemberProfile(val name: String, val phone: String, val address: String, val birth: LocalDate, val emergency: EmergencyContact, val skill: Int) {
    init { ensure(name.isNotBlank() && phone.isNotBlank() && address.isNotBlank() && skill in 1..4, "INVALID_PROFILE") }
    fun validate(today: LocalDate) { ensure(!birth.isAfter(today), "INVALID_BIRTH") }
}
data class Waiver(val version: String, val accepted: Boolean, val guardian: String?, val guardianAccepted: Boolean) {
    fun validate(birth: LocalDate, today: LocalDate) {
        ensure(version.isNotBlank() && accepted, "WAIVER_REQUIRED")
        if(Period.between(birth,today).years < 18) ensure(!guardian.isNullOrBlank() && guardianAccepted, "GUARDIAN_REQUIRED")
    }
}
data class AcceptedWaiver(val waiver: Waiver, val at: Instant)
data class Certification(val number: String, val issued: LocalDate, val expires: LocalDate, val level: Int) {
    init { ensure(number.isNotBlank() && !expires.isBefore(issued) && level in 1..4, "INVALID_CERTIFICATE") }
    fun permits(date: LocalDate, difficulty: Int) = !date.isBefore(issued) && !date.isAfter(expires) && level >= difficulty
}
data class Member(val id: UUID, val email: String, var profile: MemberProfile, var membership: Membership = Membership.ACTIVE,
    var certification: Certification? = null, var version: Long = 0, val waivers: MutableList<AcceptedWaiver> = mutableListOf()) {
    fun eligible(difficulty: Int) = membership == Membership.ACTIVE && difficulty <= minOf(4,profile.skill+1)
    fun update(profile: MemberProfile, expected: Long, waiver: Waiver?, today: LocalDate, now: Instant) {
        ensure(version == expected,"VERSION_CONFLICT"); profile.validate(today)
        if(Period.between(profile.birth,today).years < 18) {
            val proof=waiver ?: waivers.lastOrNull()?.waiver
            ensure(proof != null,"GUARDIAN_REQUIRED"); proof!!.validate(profile.birth,today)
        }
        waiver?.validate(profile.birth,today)
        this.profile=profile; if(waiver != null) waivers.add(AcceptedWaiver(waiver,now));version++
    }
    fun change(status: Membership, expected: Long) { ensure(version == expected,"VERSION_CONFLICT");membership=status;version++ }
    fun certify(value: Certification, expected: Long) { ensure(version == expected,"VERSION_CONFLICT");certification=value;version++ }
}
data class Invitation(val code: String, val expiresAt: Instant?, var consumed: Boolean = false)
interface MemberRepository { fun all(): List<Member> = emptyList(); fun get(id: UUID): Member?; fun byEmail(email: String): Member?; fun save(member: Member) }
interface InvitationRepository { fun get(code: String): Invitation?; fun save(invitation: Invitation) }
fun interface MemberFactory { fun create(email: String, profile: MemberProfile): Member }
class MembersFacade(private val members: MemberRepository, private val invitations: InvitationRepository, private val factory: MemberFactory) {
    fun all() = members.all()
    fun get(id: UUID) = members.get(id) ?: throw DomainViolation("MEMBER_NOT_FOUND")
    fun save(member: Member) = members.save(member)
    fun register(code: String,email: String,profile: MemberProfile,waiver: Waiver,now: Instant): Member {
        val invitation=invitations.get(code) ?: throw DomainViolation("INVALID_INVITATION")
        ensure(!invitation.consumed && (invitation.expiresAt == null || now < invitation.expiresAt),"INVALID_INVITATION")
        val normalized=email.trim().lowercase();ensure(normalized.matches(Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")),"INVALID_EMAIL")
        ensure(members.byEmail(normalized) == null,"DUPLICATE_EMAIL")
        val today=now.atZone(ZoneId.of("America/Toronto")).toLocalDate();profile.validate(today);waiver.validate(profile.birth,today)
        val member=factory.create(normalized,profile);member.waivers.add(AcceptedWaiver(waiver,now))
        invitation.consumed=true;invitations.save(invitation);members.save(member);return member
    }
}

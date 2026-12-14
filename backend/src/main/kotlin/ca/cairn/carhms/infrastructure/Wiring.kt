package ca.cairn.carhms.infrastructure

import ca.cairn.carhms.application.services.*
import ca.cairn.carhms.application.usecases.implementation.*
import ca.cairn.carhms.domain.*
import ca.cairn.carhms.domain.identity.*
import ca.cairn.carhms.domain.identity.Role
import ca.cairn.carhms.domain.members.*
import ca.cairn.carhms.domain.notifications.*
import ca.cairn.carhms.domain.planning.*
import ca.cairn.carhms.domain.registration.*
import ca.cairn.carhms.domain.reporting.*
import ca.cairn.carhms.domain.trails.*
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.*
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.*
import org.springframework.security.authentication.AnonymousAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.transaction.PlatformTransactionManager
import java.time.*
import java.util.UUID

class SpringCaller(private val accounts: JdbcAccounts): CallerContext {
    private val systemPrincipal=ThreadLocal<Principal?>()
    override fun current(): Principal {
        systemPrincipal.get()?.let { return it }
        val auth=SecurityContextHolder.getContext().authentication
        if(auth==null || !auth.isAuthenticated || auth is AnonymousAuthenticationToken)return Principal(null,Role.VISITOR)
        val account=accounts.byEmail(auth.name) ?: return Principal(null,Role.VISITOR)
        return Principal(account.memberId,if(auth.authorities.any { it.authority=="ROLE_ADMIN" })Role.ADMIN else Role.HIKER)
    }
    fun <T> asSystem(block: ()->T): T {val old=systemPrincipal.get();systemPrincipal.set(Principal(null,Role.SYSTEM));return try{block()}finally{systemPrincipal.set(old)}}
}
class ScheduledJobs(private val caller: SpringCaller,private val app: CairnApplication,private val planning: PlanningFacade,
    private val tx: Transactions,private val clock: RuntimeState,private val events: EventPublisher): SchedulingControl {
    @Scheduled(fixedDelayString="\${CAIRN_SCHEDULE_MS:30000}",initialDelayString="\${CAIRN_SCHEDULE_MS:30000}")
    fun scheduled(){runCatching {runNow()}}
    override fun runNow(): Map<String,Int> = caller.asSystem {
        var closed=0;var reminders=0;var finished=0
        val ids=tx.atomic {planning.all().map {it.id}}
        for(id in ids) {
            runCatching {
                val h=planning.get(id)
                if(h.status in setOf(HikeStatus.OPEN,HikeStatus.FULL) && clock.instant()>=h.details.deadline){app.closeHike(ca.cairn.carhms.application.dtos.queries.CloseHikeQuery(UUID.randomUUID(),id));closed++}
                if(clock.instant()>=h.details.startsAt && h.status !in setOf(HikeStatus.CANCELLED,HikeStatus.FINISHED)) {
                    tx.atomic {val current=planning.get(id);if(current.status !in setOf(HikeStatus.CANCELLED,HikeStatus.FINISHED)){current.finish(clock.instant());planning.save(current);events.publish(DomainEvent("HikeFinished",id.toString(),"SYSTEM",clock.instant()))}};finished++
                }else {app.sendHikeReminder(ca.cairn.carhms.application.dtos.queries.SendHikeReminderQuery(UUID.randomUUID(),id));reminders++}
            }
        }
        app.deliverPending();mapOf("closed" to closed,"remindersChecked" to reminders,"finished" to finished)
    }
}
@Configuration
@EnableScheduling
class Wiring {
    @Bean fun runtime(@Value("\${cairn.demo-enabled}") demo: Boolean)=RuntimeState(demo)
    @Bean fun crypto(@Value("\${cairn.key-file}") path: String)=RecordCrypto(path)
    @Bean fun records(jdbc: JdbcTemplate,mapper: ObjectMapper,crypto: RecordCrypto)=JdbcRecords(jdbc,mapper,crypto)
    @Bean fun transactions(manager: PlatformTransactionManager,r: JdbcRecords): Transactions=JdbcTransactions(manager,r)
    @Bean fun memberRepository(r: JdbcRecords)=JdbcMembers(r)
    @Bean fun invitationRepository(r: JdbcRecords)=JdbcInvitations(r)
    @Bean fun accountRepository(r: JdbcRecords)=JdbcAccounts(r)
    @Bean fun hikeRepository(r: JdbcRecords)=JdbcHikes(r)
    @Bean fun trailRepository(r: JdbcRecords)=JdbcTrails(r)
    @Bean fun notificationRepository(r: JdbcRecords)=JdbcNotifications(r)
    @Bean fun ledger(r: JdbcRecords): RequestLedger=JdbcLedger(r)
    @Bean fun events(r: JdbcRecords): EventPublisher=JdbcEvents(r)
    @Bean fun memberFactory()=MemberFactory {email,profile->Member(UUID.randomUUID(),email,profile)}
    @Bean fun accountFactory()=AccountFactory {member,email,hash->Account(UUID.randomUUID(),member,email,hash)}
    @Bean fun hikeFactory()=HikeFactory {organizer,trail,details->Hike(UUID.randomUUID(),organizer,trail,details)}
    @Bean fun registrationFactory()=RegistrationFactory {member,at,seq,status->Registration(UUID.randomUUID(),member,at,seq,status)}
    @Bean fun notificationFactory()=NotificationFactory {key,hike,member,kind,body->Notification(UUID.randomUUID(),key,hike,member,kind,body)}
    @Bean fun passwords()=BCryptPasswordEncoder(12)
    @Bean fun passwordHasher(passwords: BCryptPasswordEncoder)=PasswordHasher {passwords.encode(it)}
    @Bean fun caller(accounts: JdbcAccounts)=SpringCaller(accounts)
    @Bean fun identity(caller: SpringCaller)=IdentityFacade(caller)
    @Bean fun members(m: JdbcMembers,i: JdbcInvitations,f: MemberFactory)=MembersFacade(m,i,f)
    @Bean fun planning(h: JdbcHikes,f: HikeFactory)=PlanningFacade(h,f)
    @Bean fun trails(t: JdbcTrails)=TrailsFacade(t)
    @Bean fun registrations(p: PlanningFacade,m: MembersFacade,f: RegistrationFactory)=RegistrationFacade(p,m,f)
    @Bean fun notifications(n: JdbcNotifications,f: NotificationFactory)=NotificationsFacade(n,f)
    @Bean fun reporting(p: PlanningFacade)=ReportingFacade(p)
    @Bean fun weather(mapper: ObjectMapper,runtime: RuntimeState,@Value("\${cairn.weather-url}") url: String): WeatherService=OpenMeteoWeather(mapper,runtime,url)
    @Bean fun email(sender: org.springframework.mail.javamail.JavaMailSender,m: JdbcMembers,h: JdbcHikes): EmailService=SmtpEmail(sender,m,h)
    @Bean fun commands(i: IdentityFacade,m: MembersFacade,p: PlanningFacade,t: TrailsFacade,r: RegistrationFacade,n: NotificationsFacade,
        a: JdbcAccounts,af: AccountFactory,hasher: PasswordHasher,tx: Transactions,ledger: RequestLedger,events: EventPublisher,email: EmailService,weather: WeatherService,clock: RuntimeState)=
        CairnApplication(i,m,p,t,r,n,a,af,hasher,tx,ledger,events,email,weather,clock)
    @Bean fun reads(i: IdentityFacade,m: MembersFacade,p: PlanningFacade,t: TrailsFacade,n: NotificationsFacade,r: ReportingFacade,tx: Transactions,clock: RuntimeState)=ReadApplication(i,m,p,t,n,r,tx,clock)
    @Bean fun jobs(caller: SpringCaller,app: CairnApplication,p: PlanningFacade,tx: Transactions,clock: RuntimeState,events: EventPublisher)=ScheduledJobs(caller,app,p,tx,clock,events)
    @Bean fun system(i: IdentityFacade,jobs: ScheduledJobs,runtime: RuntimeState)=SystemApplication(i,jobs,runtime)
    @Bean fun catalog(mapper: ObjectMapper,t: JdbcTrails,tx: Transactions,c: RuntimeState)=CcnCatalog(mapper,t,tx,c)
    @Bean fun seed(r: JdbcRecords,tx: Transactions,m: JdbcMembers,a: JdbcAccounts,invites: JdbcInvitations,h: JdbcHikes,t: JdbcTrails,
        factory: HikeFactory,catalog: CcnCatalog,clock: RuntimeState,passwords: BCryptPasswordEncoder,@Value("\${cairn.seed-enabled}") enabled: Boolean)=ApplicationRunner {
        catalog.bootstrap()
        if(enabled) tx.atomic {
            if(m.all().isEmpty()) {
                val today=clock.instant().atZone(clock.zone).toLocalDate()
                for((email,name,admin,organizer) in listOf(Seed("admin@cairn.test","Ava Kami",true,false),Seed("organisateur@cairn.test","Rio Valden",false,true),Seed("randonneur@cairn.test","Camille Roy",false,false))) {
                    val id=UUID.randomUUID();val p=MemberProfile(name,"6135550100","Ottawa",LocalDate.of(1990,1,1),EmergencyContact("Contact de test","6135550199"),if(organizer)4 else 2)
                    val member=Member(id,email,p,certification=if(organizer)Certification("DEMO-CHEF",today.minusYears(1),today.plusYears(2),4)else null)
                    member.waivers.add(AcceptedWaiver(Waiver("v1",true,null,false),clock.instant()));m.save(member)
                    a.save(Account(UUID.randomUUID(),id,email,passwords.encode("CairnDemo2026!")));r.save("role",id.toString(),AccountRole(id,admin))
                }
                for(code in listOf("CAIRN-2026-A","CAIRN-2026-B","CAIRN-2026-MINEUR"))invites.save(Invitation(code,null))
                val organizer=m.byEmail("organisateur@cairn.test")!!
                for((index,trail) in t.all().take(3).withIndex()) {
                    val start=clock.instant().plus(Duration.ofDays((index+2).toLong()))
                    val details=HikeDetails(listOf("Découverte de la Ceinture de verdure","Une matinée sur les sentiers CCN","Petits pas, grands horizons")[index],"Une sortie conviviale sur un sentier officiel de la CCN. Rendez-vous au point indiqué sur la carte.",start,90,start.minus(Duration.ofHours(12)),if(index==0)2 else 8,trail.geometry.first().first())
                    val value=factory.create(organizer.id,trail,details);value.transitions.add(Transition(null,HikeStatus.OPEN,organizer.id.toString(),clock.instant(),"DEMO_SEED"));h.save(value)
                }
            }
        }
    }
    data class Seed(val email: String,val name: String,val admin: Boolean,val organizer: Boolean)
}

package ca.cairn.carhms.infrastructure

import ca.cairn.carhms.application.dtos.queries.*
import ca.cairn.carhms.application.usecases.implementation.*
import ca.cairn.carhms.domain.DomainViolation
import org.springframework.web.bind.annotation.*
import org.springframework.http.*
import org.springframework.security.web.csrf.CsrfToken
import java.time.LocalDate
import java.util.UUID

/** Web adaptation only: no repository or domain entity is injected into this controller. */
@RestController
@RequestMapping("/api")
class Api(private val app: CairnApplication,private val reads: ReadApplication,private val system: SystemApplication) {
    @GetMapping("/session/csrf") fun csrf(token: CsrfToken)=mapOf("token" to token.token,"headerName" to token.headerName)
    @GetMapping("/hikes") fun browse(@RequestParam(required=false) trailName: String?,@RequestParam(required=false) date: LocalDate?,@RequestParam(required=false) difficulty: TrailDifficulty?,@RequestParam(defaultValue="false") includeFull: Boolean)=app.browseHikes(BrowseHikesQuery(trailName,date,difficulty,includeFull))
    @PostMapping("/hikes") fun create(@RequestBody query: CreateHikeQuery)=mapOf("id" to app.createHike(query))
    @PostMapping("/members/register") fun register(@RequestBody query: RegisterHikerQuery)=mapOf("id" to app.registerHiker(query))
    @PostMapping("/bookings") fun join(@RequestBody query: SignUpForHikeQuery)=mapOf("id" to app.signUpForHike(query))
    @PostMapping("/bookings/cancel") fun withdraw(@RequestBody query: CancelSignUpQuery){app.cancelSignUp(query)}
    @PostMapping("/profile") fun profile(@RequestBody query: UpdateProfileQuery){app.updateProfile(query)}
    @PostMapping("/members/membership") fun membership(@RequestBody query: ChangeMembershipQuery){app.changeMembership(query)}
    @PostMapping("/members/certification") fun certification(@RequestBody query: RecordCertificationQuery){app.recordCertification(query)}
    @PostMapping("/hikes/cancel") fun cancel(@RequestBody query: CancelHikeQuery){app.cancelHike(query)}
    @GetMapping("/me") fun me()=reads.me()
    @GetMapping("/trails") fun trails()=reads.trails()
    @GetMapping("/bookings") fun mine()=reads.mine()
    @GetMapping("/managed-hikes") fun managed()=reads.managed()
    @GetMapping("/members") fun members()=reads.members()
    @GetMapping("/reports/usage") fun report(@RequestParam trail: String,@RequestParam from: LocalDate,@RequestParam to: LocalDate)=reads.usage(trail,from,to)
    @GetMapping("/notifications") fun notifications()=reads.notifications()
    @GetMapping("/admin/status") fun status()=system.status()
    @PostMapping("/admin/jobs") fun jobs()=system.runNow()
    @PostMapping("/admin/clock") fun clock(@RequestBody query: AdvanceQuery){system.advance(query.hours)}
    @PostMapping("/admin/weather") fun weather(@RequestBody query: WeatherQuery){system.weatherOffline(query.offline)}
}
data class AdvanceQuery(val hours: Long)
data class WeatherQuery(val offline: Boolean)
@RestControllerAdvice
class Errors {
    @ExceptionHandler(DomainViolation::class)
    fun domain(error: DomainViolation): ResponseEntity<Map<String,String>> {
        val status=when(error.code){"UNAUTHENTICATED"->HttpStatus.UNAUTHORIZED;"FORBIDDEN","DEMO_DISABLED"->HttpStatus.FORBIDDEN;"MEMBER_NOT_FOUND","HIKE_NOT_FOUND"->HttpStatus.NOT_FOUND;else->HttpStatus.CONFLICT}
        return ResponseEntity.status(status).body(mapOf("code" to error.code))
    }
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException::class,org.springframework.web.method.annotation.MethodArgumentTypeMismatchException::class)
    fun badRequest(): ResponseEntity<Map<String,String>> = ResponseEntity.badRequest().body(mapOf("code" to "INVALID_REQUEST"))
    @ExceptionHandler(Exception::class)
    fun unexpected(): ResponseEntity<Map<String,String>> = ResponseEntity.status(500).body(mapOf("code" to "INTERNAL_ERROR"))
}

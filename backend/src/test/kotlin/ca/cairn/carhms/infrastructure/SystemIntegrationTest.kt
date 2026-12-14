package ca.cairn.carhms.infrastructure

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.time.Instant
import java.util.UUID

@SpringBootTest(properties=["spring.datasource.url=jdbc:h2:mem:system;MODE=PostgreSQL;DB_CLOSE_DELAY=-1","cairn.key-file=./build/test-key/aes.key","CAIRN_SCHEDULE_MS=3600000"])
@AutoConfigureMockMvc
class SystemIntegrationTest {
 @Autowired lateinit var mvc: MockMvc
 @Autowired lateinit var mapper: ObjectMapper
 @Autowired lateinit var records: JdbcRecords
 @Autowired lateinit var accounts: JdbcAccounts
 @Autowired lateinit var members: JdbcMembers
 @Autowired lateinit var commands: ca.cairn.carhms.application.usecases.implementation.CairnApplication
 @Autowired lateinit var notificationRepository: JdbcNotifications
 @Autowired lateinit var hikeRepository: JdbcHikes
 @Autowired lateinit var passwords: org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
 private fun login(email:String): MockHttpSession = mvc.perform(post("/api/auth/login").with(csrf()).param("username",email).param("password","CairnDemo2026!"))
   .andExpect(status().isOk).andReturn().request.session as MockHttpSession
 @Test fun `public browser sees open hikes but never member data`() {
   val text=mvc.perform(get("/api/hikes")).andExpect(status().isOk).andReturn().response.contentAsString
   assertFalse(text.contains("@cairn.test"));assertFalse(text.contains("613555"));assertTrue(mapper.readTree(text).size()>=3)
   mvc.perform(get("/api/me")).andExpect(status().isUnauthorized)
   mvc.perform(get("/api/hikes").param("includeFull","true")).andExpect(status().isUnauthorized)
 }
 @Test fun `CSRF sessions and logout are enforced`() {
   mvc.perform(post("/api/auth/login").param("username","admin@cairn.test").param("password","CairnDemo2026!")).andExpect(status().isForbidden)
   val session=login("admin@cairn.test")
   mvc.perform(get("/api/me").session(session)).andExpect(status().isOk).andExpect(jsonPath("$.role").value("ADMIN"))
   mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isOk)
   mvc.perform(get("/api/me")).andExpect(status().isUnauthorized)
 }
 @Test fun `ordinary member cannot administer or create hikes`() {
   val session=login("randonneur@cairn.test")
   mvc.perform(get("/api/members").session(session)).andExpect(status().isForbidden)
   mvc.perform(post("/api/admin/jobs").session(session).with(csrf())).andExpect(status().isForbidden)
   val trail=mapper.readTree(mvc.perform(get("/api/trails").session(session)).andReturn().response.contentAsString).first()
   val now=Instant.now()
   val query=mapOf("requestId" to UUID.randomUUID(),"trailCcnId" to trail["ccnId"].asText(),"title" to "Forbidden","description" to "Test","startsAt" to now.plusSeconds(172800),"registrationDeadline" to now.plusSeconds(86400),"durationMinutes" to 60,"capacity" to 2)
   mvc.perform(post("/api/hikes").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(query))).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("ORGANIZER_INELIGIBLE"))
 }
 @Test fun `real persistence encrypts profiles and BCrypt protects passwords`() {
   val account=accounts.byEmail("randonneur@cairn.test")!!
   assertTrue(passwords.matches("CairnDemo2026!",account.passwordHash));assertNotEquals("CairnDemo2026!",account.passwordHash)
   val payloads=records.jdbc.queryForList("SELECT payload FROM app_records",String::class.java)
   assertTrue(payloads.isNotEmpty());assertTrue(payloads.none { it.contains("cairn.test") || it.contains("Camille Roy") || it.startsWith("{") })
   assertEquals("Camille Roy",members.get(account.memberId)!!.profile.name)
 }
 @Test fun `creation custom meeting point booking and cancellation reach database`() {
   val organizer=login("organisateur@cairn.test");val member=login("randonneur@cairn.test")
   val trail=mapper.readTree(mvc.perform(get("/api/trails").session(organizer)).andReturn().response.contentAsString).first()
   val now=Instant.now();val req=UUID.randomUUID()
   val query=mapOf("requestId" to req,"trailCcnId" to trail["ccnId"].asText(),"title" to "Intégration point personnalisé","description" to "Tracé CCN réel","startsAt" to now.plusSeconds(172800),"registrationDeadline" to now.plusSeconds(86400),"durationMinutes" to 90,"capacity" to 1,"meetingPoint" to mapOf("latitude" to 45.42,"longitude" to -75.7))
   fun create()=mvc.perform(post("/api/hikes").session(organizer).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(query))).andExpect(status().isOk).andReturn().response.contentAsString
   val id=mapper.readTree(create())["id"].asText();assertEquals(id,mapper.readTree(create())["id"].asText())
   val public=mapper.readTree(mvc.perform(get("/api/hikes")).andReturn().response.contentAsString).find { it["id"].asText()==id }!!
   assertEquals(45.42,public["meetingCoordinates"]["latitude"].asDouble());assertTrue(public["geometry"].isArray)
   val signup=mapOf("requestId" to UUID.randomUUID(),"hikeId" to id)
   val booking=mapper.readTree(mvc.perform(post("/api/bookings").session(member).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(signup))).andExpect(status().isOk).andReturn().response.contentAsString)["id"].asText()
   assertTrue(mapper.readTree(mvc.perform(get("/api/bookings").session(member)).andReturn().response.contentAsString).any { it["id"].asText()==booking && it["status"].asText()=="CONFIRMED" })
   mvc.perform(post("/api/bookings/cancel").session(member).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(mapOf("requestId" to UUID.randomUUID(),"registrationId" to booking)))).andExpect(status().isOk)
 }
 @Test fun `obsolete reminder suppression survives a fresh JDBC read`() {
   val hike=hikeRepository.all().first()
   val recipient=accounts.byEmail("admin@cairn.test")!!.memberId
   val reminder=ca.cairn.carhms.domain.notifications.Notification(UUID.randomUUID(),"stale-"+UUID.randomUUID(),hike.id,recipient,"REMINDER","Obsolete")
   notificationRepository.save(reminder)
   commands.deliverPending()
   assertEquals(ca.cairn.carhms.domain.notifications.Delivery.SUPPRESSED,notificationRepository.all().first { it.id==reminder.id }.delivery)
 }

}

package ca.cairn.carhms.domain.notifications
import ca.cairn.carhms.domain.*
import java.time.Instant
import java.util.UUID

enum class Delivery { PENDING, DELIVERED, SUPPRESSED }
data class Notification(val id: UUID,val key: String,val hikeId: UUID,val memberId: UUID,val kind: String,val body: String,
    var delivery: Delivery = Delivery.PENDING,var deliveredAt: Instant? = null)
interface NotificationRepository { fun all(): List<Notification>; fun save(value: Notification) }
fun interface NotificationFactory { fun create(key: String,hikeId: UUID,memberId: UUID,kind: String,body: String): Notification }
class NotificationsFacade(private val repository: NotificationRepository,private val factory: NotificationFactory) {
    fun queue(key: String,hikeId: UUID,memberId: UUID,kind: String,body: String): Notification {
        repository.all().find { it.key == key }?.let { return it }
        return factory.create(key,hikeId,memberId,kind,body).also { repository.save(it) }
    }
    fun all() = repository.all()
    fun delivered(value: Notification,at: Instant) { value.delivery=Delivery.DELIVERED;value.deliveredAt=at;repository.save(value) }
    fun suppressed(value: Notification) { value.delivery=Delivery.SUPPRESSED;repository.save(value) }
    fun suppressReminders(hikeId: UUID): List<Notification> = all().filter { it.hikeId == hikeId && it.kind == "REMINDER" && it.delivery == Delivery.PENDING }.onEach { it.delivery=Delivery.SUPPRESSED;repository.save(it) }
}

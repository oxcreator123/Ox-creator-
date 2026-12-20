package os.vesper.launcher
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
/** Active only after the user grants notification access in Android settings. Nothing is stored or sent anywhere. */
class VesperListener : NotificationListenerService() {
    companion object { @Volatile var inst: VesperListener? = null; @Volatile var onChange: (() -> Unit)? = null }
    override fun onListenerConnected() { inst = this; onChange?.invoke() }
    override fun onListenerDisconnected() { inst = null }
    override fun onNotificationPosted(sbn: StatusBarNotification) { onChange?.invoke() }
    override fun onNotificationRemoved(sbn: StatusBarNotification) { onChange?.invoke() }
}

package os.vesper.launcher

import android.app.ActivityManager
import android.app.DownloadManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.util.Base64
import android.util.DisplayMetrics
import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** The ONLY surface JavaScript can reach. Every method validates input and preserves Android security boundaries. */
class Bridge(private val a: MainActivity) {
    private val pm = a.packageManager
    private val ui = SecureStore(a, "vesper_ui")
    private val sec = SecureStore(a, "vesper_sec")
    private val icons = HashMap<String, String>()
    private val keyRx = Regex("^[A-Za-z0-9._-]{1,64}$")
    private val pkgRx = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    private fun j(vararg p: Pair<String, Any?>) = JSONObject().also { o -> p.forEach { o.put(it.first, it.second) } }.toString()
    private fun start(i: Intent): Boolean = try { a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
    private fun hidden(): Set<String> = (sec.get("hidden") ?: "").split(",").filter { it.isNotEmpty() }.toSet()
    private fun launchable() = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    private fun isLaunchable(p: String) = pkgRx.matches(p) && pm.getLaunchIntentForPackage(p) != null

    // ---- secure preferences (UI state) ----
    @JavascriptInterface fun getPrefs(): String {
        val o = JSONObject()
        ui.all().forEach { (k, v) -> if (v is String) o.put(k, v) }
        return o.toString()
    }
    @JavascriptInterface fun putPref(k: String, v: String): Boolean {
        if (!keyRx.matches(k) || v.length > 20000) return false
        ui.put(k, v)
        return true
    }

    // ---- apps (banking & UPI compatible: uses standard Android launch intents) ----
    private fun icon(p: String, r: android.content.pm.ResolveInfo): String = icons.getOrPut(p) {
        val d = r.loadIcon(pm)
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 96, 96)
        d.draw(Canvas(b))
        enc(b)
    }
    private fun enc(b: Bitmap): String {
        val s = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.PNG, 95, s)
        return Base64.encodeToString(s.toByteArray(), Base64.NO_WRAP)
    }

    @JavascriptInterface fun getApps() {
        Thread {
            val hid = hidden()
            val arr = JSONArray()
            launchable().sortedBy { it.loadLabel(pm).toString().lowercase() }.forEach { r ->
                val p = r.activityInfo.packageName
                if (p != a.packageName) {
                    val installTime = try { pm.getPackageInfo(p, 0).firstInstallTime } catch (_: Exception) { 0L }
                    arr.put(JSONObject()
                        .put("pkg", p)
                        .put("label", r.loadLabel(pm).toString())
                        .put("icon", icon(p, r))
                        .put("pay", p in Known.payment)
                        .put("hidden", p in hid)
                        .put("installed", installTime))
                }
            }
            a.js("V.onApps", arr.toString())
        }.start()
    }

    @JavascriptInterface fun launch(p: String): Boolean {
        if (!isLaunchable(p)) return false
        val i = pm.getLaunchIntentForPackage(p) ?: return false
        return start(i)
    }

    @JavascriptInterface fun setHidden(p: String, hide: Boolean): Boolean {
        if (!pkgRx.matches(p)) return false
        val s = hidden().toMutableSet()
        if (hide) s.add(p) else s.remove(p)
        sec.put("hidden", s.joinToString(","))
        return true
    }

    @JavascriptInterface fun appInfo(p: String): Boolean =
        pkgRx.matches(p) && start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$p")))

    @JavascriptInterface fun uninstall(p: String): Boolean =
        isLaunchable(p) && start(Intent(Intent.ACTION_DELETE, Uri.parse("package:$p")))

    @JavascriptInterface fun launchDefault(kind: String): Boolean {
        val cat = mapOf(
            "sms" to Intent.CATEGORY_APP_MESSAGING,
            "browser" to Intent.CATEGORY_APP_BROWSER,
            "gallery" to Intent.CATEGORY_APP_GALLERY,
            "music" to Intent.CATEGORY_APP_MUSIC,
            "calculator" to Intent.CATEGORY_APP_CALCULATOR,
            "calendar" to Intent.CATEGORY_APP_CALENDAR
        )
        val i: Intent = when (kind) {
            "dial" -> Intent(Intent.ACTION_DIAL)
            "clock" -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            "maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
            "gallery" -> return openGallery()
            "files" -> return openFileManager()
            "downloads" -> return openDownloads()
            else -> cat[kind]?.let { Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, it) } ?: return false
        }
        return start(i)
    }

    // ---- Screenshot (captures Vesper's own window, never other apps) ----
    @JavascriptInterface fun captureScreenshot(): Boolean {
        a.runOnUiThread { a.captureScreenshot() }
        return true
    }

    // ---- Screen recording (Android consent + foreground service) ----
    @JavascriptInterface fun startScreenRecording(): Boolean {
        a.runOnUiThread { a.requestScreenRecording() }
        return true
    }

    @JavascriptInterface fun stopScreenRecording(): Boolean {
        a.runOnUiThread { a.stopScreenRecording() }
        return true
    }

    // ---- Gallery (Android Photo Picker / fallback) ----
    @JavascriptInterface fun openGallery(): Boolean {
        val galleryIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)
        if (start(galleryIntent)) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && start(Intent(MediaStore.ACTION_PICK_IMAGES))) return true
        return start(Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI))
    }

    // ---- File Manager & Downloads (SAF, no broad storage permission required) ----
    @JavascriptInterface fun openFileManager(): Boolean {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        return start(i) || openDownloads()
    }

    @JavascriptInterface fun openDownloads(): Boolean {
        return start(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
    }

    // ---- System panels (allow-list; Android decides what happens next) ----
    @JavascriptInterface fun openPanel(name: String): Boolean {
        val act = mapOf(
            "wifi" to Settings.ACTION_WIFI_SETTINGS,
            "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
            "mobile" to Settings.ACTION_NETWORK_OPERATOR_SETTINGS,
            "airplane" to Settings.ACTION_AIRPLANE_MODE_SETTINGS,
            "battery" to Settings.ACTION_BATTERY_SAVER_SETTINGS,
            "location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
            "hotspot" to Settings.ACTION_WIRELESS_SETTINGS,
            "display" to Settings.ACTION_DISPLAY_SETTINGS,
            "sound" to Settings.ACTION_SOUND_SETTINGS,
            "dndaccess" to Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
            "listener" to "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS",
            "apps" to Settings.ACTION_APPLICATION_SETTINGS,
            "storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            "cast" to Settings.ACTION_CAST_SETTINGS,
            "date" to Settings.ACTION_DATE_SETTINGS,
            "locale" to Settings.ACTION_LOCALE_SETTINGS,
            "accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
            "privacy" to Settings.ACTION_PRIVACY_SETTINGS,
            "security" to Settings.ACTION_SECURITY_SETTINGS,
            "system" to Settings.ACTION_SETTINGS
        )[name] ?: return false
        return start(Intent(act))
    }

    @JavascriptInterface fun openSystemSettings(): Boolean = openPanel("system")

    // ---- Real device controls ----
    @JavascriptInterface fun torch(on: Boolean): String = try {
        val cm = a.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            val c = cm.getCameraCharacteristics(it)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
        if (id == null) j("ok" to false, "error" to "This device has no flashlight.")
        else { cm.setTorchMode(id, on); j("ok" to true, "on" to on) }
    } catch (_: Exception) {
        j("ok" to false, "error" to "Flashlight is in use by another app.")
    }

    @JavascriptInterface fun setBrightness(v: Double) {
        val f = v.coerceIn(0.05, 1.0).toFloat()
        a.runOnUiThread {
            val lp = a.window.attributes
            lp.screenBrightness = f
            a.window.attributes = lp
        }
    }

    private val audio get() = a.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @JavascriptInterface fun getVolume(): Double =
        audio.getStreamVolume(AudioManager.STREAM_MUSIC).toDouble() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    @JavascriptInterface fun setVolume(v: Double) {
        val m = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (v.coerceIn(0.0, 1.0) * m).toInt(), 0)
    }

    @JavascriptInterface fun ringer(mode: String?): String = try {
        val m = mapOf("normal" to AudioManager.RINGER_MODE_NORMAL, "vibrate" to AudioManager.RINGER_MODE_VIBRATE, "silent" to AudioManager.RINGER_MODE_SILENT)
        if (mode != null && mode in m) audio.ringerMode = m.getValue(mode)
        j("ok" to true, "mode" to (m.entries.firstOrNull { it.value == audio.ringerMode }?.key ?: "normal"))
    } catch (_: SecurityException) {
        j("ok" to false, "error" to "Android requires Do Not Disturb access for silent mode.")
    }

    private val nm get() = a.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    @JavascriptInterface fun dnd(): String =
        j("granted" to nm.isNotificationPolicyAccessGranted, "on" to (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL))

    @JavascriptInterface fun setDnd(on: Boolean): String {
        if (!nm.isNotificationPolicyAccessGranted) return j("granted" to false, "on" to false)
        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
        return dnd()
    }

    // ---- Internet connectivity (read-only; Android owns network controls) ----
    @JavascriptInterface fun connectivity(): String = try {
        val cm = a.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        j(
            "connected" to (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)),
            "validated" to (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true),
            "wifi" to (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true),
            "cellular" to (caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true),
            "ethernet" to (caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true)
        )
    } catch (_: Exception) { j("connected" to false, "validated" to false) }

    // ---- Device information (read directly from Android) ----
    @JavascriptInterface fun battery(): String {
        val i = a.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return j("ok" to false)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / scale
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val health = mapOf(
            BatteryManager.BATTERY_HEALTH_GOOD to "Good",
            BatteryManager.BATTERY_HEALTH_OVERHEAT to "Overheated",
            BatteryManager.BATTERY_HEALTH_DEAD to "Dead",
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE to "Over voltage",
            BatteryManager.BATTERY_HEALTH_COLD to "Cold"
        )[i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)] ?: "Unknown"
        return j(
            "ok" to true,
            "level" to lvl,
            "charging" to (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL),
            "temp" to i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0,
            "health" to health
        )
    }

    @JavascriptInterface fun deviceInfo(): String {
        val sf = StatFs(Environment.getDataDirectory().path)
        val mi = ActivityManager.MemoryInfo()
        (a.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        val dm: DisplayMetrics = a.resources.displayMetrics
        return j(
            "manufacturer" to Build.MANUFACTURER,
            "model" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "android" to Build.VERSION.RELEASE,
            "sdk" to Build.VERSION.SDK_INT,
            "abi" to (Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"),
            "screen" to "${dm.widthPixels}x${dm.heightPixels} (${dm.densityDpi} dpi)",
            "storageFree" to sf.availableBytes,
            "storageTotal" to sf.totalBytes,
            "ramFree" to mi.availMem,
            "ramTotal" to mi.totalMem
        )
    }

    // ---- Notifications (needs user-granted notification access) ----
    @JavascriptInterface fun listenerEnabled(): Boolean =
        (Settings.Secure.getString(a.contentResolver, "enabled_notification_listeners") ?: "").contains(a.packageName)

    @JavascriptInterface fun notifications(): String {
        val l = VesperListener.inst ?: return j("ok" to false)
        val arr = JSONArray()
        (l.activeNotifications ?: emptyArray<StatusBarNotification>())
            .filter { it.isClearable && it.notification.visibility != Notification.VISIBILITY_SECRET && it.packageName != a.packageName }
            .takeLast(40)
            .forEach { s ->
                val n = s.notification
                val ex = n.extras
                val redact = s.packageName in Known.payment || n.visibility == Notification.VISIBILITY_PRIVATE
                val label = try { pm.getApplicationLabel(pm.getApplicationInfo(s.packageName, 0)).toString() } catch (_: Exception) { s.packageName }
                arr.put(JSONObject()
                    .put("key", s.key)
                    .put("pkg", s.packageName)
                    .put("app", label)
                    .put("time", s.postTime)
                    .put("title", if (redact) JSONObject.NULL else ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: JSONObject.NULL)
                    .put("text", if (redact) JSONObject.NULL else ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: JSONObject.NULL))
            }
        return j("ok" to true, "list" to arr)
    }

    @JavascriptInterface fun dismiss(key: String): Boolean {
        val l = VesperListener.inst ?: return false
        if (l.activeNotifications?.none { it.key == key } != false) return false
        l.cancelNotification(key)
        return true
    }

    // ---- Media sessions (via notification access) ----
    private fun ctl(): MediaController? = try {
        (a.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager)
            .getActiveSessions(ComponentName(a, VesperListener::class.java))
            .firstOrNull()
    } catch (_: Exception) { null }

    @JavascriptInterface fun media(): String {
        val c = ctl() ?: return j("ok" to false)
        val m = c.metadata ?: return j("ok" to false)
        val art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART)
        return j(
            "ok" to true,
            "title" to m.getString(MediaMetadata.METADATA_KEY_TITLE),
            "artist" to m.getString(MediaMetadata.METADATA_KEY_ARTIST),
            "playing" to (c.playbackState?.state == PlaybackState.STATE_PLAYING),
            "art" to art?.let { enc(Bitmap.createScaledBitmap(it, 160, 160, true)) }
        )
    }

    @JavascriptInterface fun mediaCmd(cmd: String): Boolean {
        val t = ctl()?.transportControls ?: return false
        when (cmd) {
            "play" -> t.play()
            "pause" -> t.pause()
            "next" -> t.skipToNext()
            "prev" -> t.skipToPrevious()
            else -> return false
        }
        return true
    }

    // ---- App heuristic security review ----
    @JavascriptInterface fun scanApp(p: String): String =
        if (!pkgRx.matches(p)) j("error" to "bad package")
        else try { Scanner.scan(a, p, sec).toString() } catch (_: Exception) { j("error" to "unreadable") }

    @JavascriptInterface fun scanAll() {
        Thread {
            val arr = JSONArray()
            val res = ArrayList<JSONObject>()
            launchable().map { it.activityInfo.packageName }.distinct().filter { it != a.packageName }.forEach {
                try { res.add(Scanner.scan(a, it, sec)) } catch (_: Exception) {}
            }
            res.sortByDescending { it.getInt("score") }
            res.forEach { arr.put(it) }
            a.js("V.onScan", arr.toString())
        }.start()
    }
}

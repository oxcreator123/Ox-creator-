package os.vesper.launcher
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** 15 different static checks per app. Heuristic review of declared capabilities: it is NOT an antivirus and cannot detect malware. */
object Scanner {
    const val CHECKS = 15
    fun scan(c: Context, pkg: String, sec: SecureStore): JSONObject {
        val pm = c.packageManager
        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS
        val pi = pm.getPackageInfo(pkg, flags)
        val ai = pi.applicationInfo ?: throw IllegalStateException("no appinfo")
        val perms = pi.requestedPermissions?.toSet() ?: emptySet()
        val out = JSONArray(); var score = 0
        fun chk(t: String, bad: Boolean, sev: Int, d: String) { if (bad) { out.put(JSONObject().put("t", t).put("s", sev).put("d", d)); score += sev } }
        val system = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0
        // 1 signing key continuity (trust on first use)
        val si = pi.signingInfo
        val certs = if (si == null) emptyArray() else if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        val hash = if (certs.isNotEmpty()) MessageDigest.getInstance("SHA-256").digest(certs.last().toByteArray()).joinToString("") { "%02x".format(it) } else ""
        val known = sec.get("sig.$pkg")
        if (known == null && hash.isNotEmpty()) sec.put("sig.$pkg", hash)
        chk("Signing key changed", known != null && hash.isNotEmpty() && known != hash, 4, "The signing certificate differs from the one Vesper first saw. This can happen with a hijacked or repackaged app.")
        // 2 valid signature present
        chk("No signing certificate", hash.isEmpty(), 4, "Android reports no signing certificate for this app.")
        // 3 install source
        val inst = if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName else @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
        val sideloaded = !system && (inst == null || inst !in Known.stores)
        chk("Installed outside an app store", sideloaded, 2, "Installer: ${inst ?: "unknown / sideloaded"}.")
        // 4 debuggable
        chk("Debuggable build", ai.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0, 4, "Debuggable apps can be inspected and manipulated by other tools.")
        // 5 SMS access (OTP exposure)
        chk("Can read SMS", "android.permission.READ_SMS" in perms || "android.permission.RECEIVE_SMS" in perms, 3, "Can read text messages, which may include one-time codes.")
        // 6 draw over other apps
        chk("Can draw over other apps", "android.permission.SYSTEM_ALERT_WINDOW" in perms, 2, "Overlays are used for tapjacking and fake login screens.")
        // 7 accessibility service
        chk("Accessibility service", pi.services?.any { it.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE" } == true, 4, "Accessibility services can read the screen and act on your behalf.")
        // 8 device admin
        chk("Device admin receiver", pi.receivers?.any { it.permission == "android.permission.BIND_DEVICE_ADMIN" } == true, 2, "Can request control over lock and wipe policies.")
        // 9 can install other apps
        chk("Can install other apps", "android.permission.REQUEST_INSTALL_PACKAGES" in perms, 2, "Can prompt to install further packages.")
        // 10 notification listener
        chk("Reads notifications", pi.services?.any { it.permission == "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" } == true, 2, "Can read notifications from other apps.")
        // 11 cleartext traffic
        chk("Allows unencrypted traffic", ai.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC != 0, 1, "Allows plain HTTP connections.")
        // 12 old target SDK
        chk("Targets an old Android version", ai.targetSdkVersion < 28, 1, "Targets API ${ai.targetSdkVersion}, so newer sandbox protections do not apply to it.")
        // 13 number of dangerous permissions
        var dangerous = 0
        for (p in perms) try { val l = pm.getPermissionInfo(p, 0).protectionLevel and PermissionInfo.PROTECTION_MASK_BASE; if (l == PermissionInfo.PROTECTION_DANGEROUS) dangerous++ } catch (e: Exception) {}
        chk("Many sensitive permissions", dangerous > 8, 2, "Requests $dangerous sensitive permissions.")
        // 14 all-files / background location / package list
        chk("Broad data access", "android.permission.MANAGE_EXTERNAL_STORAGE" in perms || "android.permission.ACCESS_BACKGROUND_LOCATION" in perms || "android.permission.QUERY_ALL_PACKAGES" in perms, 2, "Requests all-files access, background location or the full app list.")
        // 15 newly installed from unknown source
        chk("New and unverified", sideloaded && System.currentTimeMillis() - pi.firstInstallTime < 86_400_000L, 2, "Installed less than 24 hours ago from outside a store.")
        val level = if (score >= 8) "high" else if (score >= 3) "review" else "low"
        return JSONObject().put("pkg", pkg).put("label", pm.getApplicationLabel(ai).toString()).put("checks", CHECKS)
            .put("score", score).put("level", level).put("findings", out).put("system", system)
    }
}

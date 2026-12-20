package os.vesper.launcher

import android.Manifest
import android.app.Activity
import android.media.projection.MediaProjectionManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Bitmap
import android.content.ContentValues
import android.provider.MediaStore
import android.view.PixelCopy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import java.io.ByteArrayInputStream

/** Hosts the Vesper OS 2.0 UI as the home screen. WebView loads only packaged local assets. */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var bridge: Bridge
    private val host = "appassets.androidplatform.net"
    private var pendingCameraRequest: PermissionRequest? = null
    private var cameraManager: CameraManager? = null
    private var receiverRegistered = false
    private var recordingRequestPending = false
    private var recordingReceiverRegistered = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            js("V.onTorch", enabled.toString())
        }
    }

    fun js(fn: String, json: String) {
        val q = JSONObject.quote(json)
        runOnUiThread {
            if (::web.isInitialized) {
                web.evaluateJavascript("if(typeof $fn==='function')$fn(JSON.parse($q))", null)
            }
        }
    }

    private val recordingRx = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val message = intent.getStringExtra(ScreenRecordService.EXTRA_STATUS) ?: "Recording status updated"
            js("V.onRecording", JSONObject.quote(message))
        }
    }

    private val pkgRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val p = i.data?.schemeSpecificPart ?: return
            if (i.action == Intent.ACTION_PACKAGE_REMOVED && !i.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                bridge.getApps()
                return
            }
            Thread {
                val r = bridge.scanApp(p)
                js("V.onInstall", r)
                bridge.getApps()
            }.start()
        }
    }


    /** Captures Vesper's own window only. Android intentionally prevents ordinary apps
     * from silently capturing other apps or secure banking screens. */
    fun captureScreenshot() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            js("V.onScreenshot", "Screenshot needs Android 8 or newer."); return
        }
        val decor = window.decorView
        val width = decor.width
        val height = decor.height
        if (width <= 0 || height <= 0) {
            js("V.onScreenshot", "Screen is not ready."); return
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(window, bitmap, { result ->
            if (result != PixelCopy.SUCCESS) {
                bitmap.recycle()
                js("V.onScreenshot", "Android could not capture this screen.")
                return@request
            }
            try {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "Vesper_$stamp.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Vesper")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create image")
                contentResolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw IllegalStateException("Could not encode image")
                } ?: throw IllegalStateException("Could not write image")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    contentResolver.update(uri, values, null, null)
                }
                js("V.onScreenshot", "Saved to Pictures/Vesper")
            } catch (e: Exception) {
                js("V.onScreenshot", "Screenshot failed: ${e.message ?: "storage error"}")
            } finally { bitmap.recycle() }
        }, Handler(Looper.getMainLooper()))
    }


    /** Starts the Android-owned MediaProjection consent flow. Recording never begins silently. */
    fun requestScreenRecording() {
        if (recordingRequestPending) return
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        recordingRequestPending = true
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), REQ_SCREEN_CAPTURE)
    }

    fun stopScreenRecording() {
        val i = Intent(this, ScreenRecordService::class.java).setAction(ScreenRecordService.ACTION_STOP)
        try { startService(i) } catch (_: Exception) { }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_SCREEN_CAPTURE) return
        recordingRequestPending = false
        if (resultCode != RESULT_OK || data == null) {
            js("V.onRecording", JSONObject.quote("Screen recording permission was not granted."))
            return
        }
        val service = Intent(this, ScreenRecordService::class.java).apply {
            action = ScreenRecordService.ACTION_START
            putExtra(ScreenRecordService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenRecordService.EXTRA_RESULT_DATA, data)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service) else startService(service)
        } catch (e: Exception) {
            js("V.onRecording", JSONObject.quote("Could not start recording: ${e.message ?: "service error"}"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bridge = Bridge(this)
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web = WebView(this).apply {
            setBackgroundColor(0xFF05070D.toInt())
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = false
                safeBrowsingEnabled = true
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? =
                    if (r.url.host == host) loader.shouldInterceptRequest(r.url)
                    else WebResourceResponse(
                        "text/plain", "utf-8", 403, "Blocked",
                        emptyMap(), ByteArrayInputStream(ByteArray(0))
                    )
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = r.url.host != host
            }
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(r: PermissionRequest) = runOnUiThread {
                    if (r.origin.host != host) {
                        r.deny()
                        return@runOnUiThread
                    }
                    if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        r.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
                    } else {
                        pendingCameraRequest?.deny()
                        pendingCameraRequest = r
                        requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
                    }
                }
            }
            addJavascriptInterface(bridge, "VesperNative")
            loadUrl("https://$host/assets/vesper/index.html")
        }

        setContentView(web)
        immersive()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(pkgRx, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(pkgRx, filter)
        }
        receiverRegistered = true

        val recordingFilter = IntentFilter(ScreenRecordService.ACTION_STATUS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(recordingRx, recordingFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(recordingRx, recordingFilter)
        }
        recordingReceiverRegistered = true

        VesperListener.onChange = { js("V.onNotifChange", "{}") }
        cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        cameraManager?.registerTorchCallback(torchCallback, null)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CAMERA) {
            val req = pendingCameraRequest
            pendingCameraRequest = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                req?.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
            } else {
                req?.deny()
            }
        }
    }

    private fun immersive() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (::web.isInitialized) web.evaluateJavascript("window.Vesper&&Vesper.home()", null)
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized) web.evaluateJavascript("window.V&&V.onResume&&V.onResume()", null)
    }

    override fun onDestroy() {
        pendingCameraRequest?.deny()
        pendingCameraRequest = null
        if (receiverRegistered) {
            try { unregisterReceiver(pkgRx) } catch (_: Exception) {}
            receiverRegistered = false
        }
        cameraManager?.unregisterTorchCallback(torchCallback)
        if (recordingReceiverRegistered) {
            try { unregisterReceiver(recordingRx) } catch (_: Exception) {}
            recordingReceiverRegistered = false
        }
        VesperListener.onChange = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (::web.isInitialized) web.evaluateJavascript("window.Vesper&&Vesper.back()", null)
    }

    companion object {
        private const val REQ_CAMERA = 1001
        private const val REQ_SCREEN_CAPTURE = 1002
    }
}

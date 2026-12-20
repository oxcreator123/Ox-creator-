package os.vesper.launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** User-consented screen recording. Android secure surfaces remain protected by the OS. */
class ScreenRecordService : Service() {
    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var outputUri: Uri? = null
    private var outputFile: File? = null
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopRecording(); return START_NOT_STICKY }
        if (intent?.action != ACTION_START || started) return START_NOT_STICKY
        createChannel()
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Vesper screen recording")
            .setContentText("Recording is active. Tap Stop in Vesper to finish.")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(NOTIFICATION_ID, notification)

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        @Suppress("DEPRECATION")
        val data = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java) else intent.getParcelableExtra(EXTRA_RESULT_DATA) as? Intent
        if (resultCode != RESULT_OK || data == null) { fail("Screen capture permission data is missing."); return START_NOT_STICKY }
        try { begin(resultCode, data) } catch (e: Exception) { fail("Recording could not start: ${e.message ?: "unknown error"}") }
        return START_NOT_STICKY
    }

    private fun begin(resultCode: Int, data: Intent) {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        val width = (metrics.widthPixels / 2) * 2
        val height = (metrics.heightPixels / 2) * 2
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopRecording() }
        }, null)

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val path: String
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, "Vesper_$stamp.mp4")
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Vesper")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            outputUri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create video in Movies/Vesper")
            path = contentResolver.openFileDescriptor(outputUri!!, "w")?.use { pfd ->
                // MediaRecorder requires a path on API 29+; use app-private temp output and publish after stop.
                pfd.close()
                val tmp = File(cacheDir, "Vesper_$stamp.mp4")
                outputFile = tmp
                tmp.absolutePath
            } ?: throw IllegalStateException("Could not prepare video output")
        } else {
            val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir
            if (!dir.exists()) dir.mkdirs()
            outputFile = File(dir, "Vesper_$stamp.mp4")
            path = outputFile!!.absolutePath
        }

        @Suppress("DEPRECATION")
        val mr = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
        recorder = mr
        mr.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        mr.setVideoEncodingBitRate(6_000_000)
        mr.setVideoFrameRate(30)
        mr.setVideoSize(width.coerceAtMost(1920), height.coerceAtMost(1920))
        mr.setOutputFile(path)
        mr.prepare()
        display = projection?.createVirtualDisplay("VesperScreenRecord", width, height, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, mr.surface, null, null)
        mr.start()
        started = true
        sendStatus("Screen recording started")
    }

    private fun sendStatus(message: String) {
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_STATUS, message))
    }

    private fun fail(message: String) {
        sendStatus(message)
        stopRecording()
    }

    private fun stopRecording() {
        if (!started && recorder == null) { stopSelf(); return }
        started = false
        try { recorder?.stop() } catch (_: Exception) { }
        try { recorder?.reset() } catch (_: Exception) { }
        recorder?.release(); recorder = null
        display?.release(); display = null
        val activeProjection = projection
        projection = null
        try { activeProjection?.stop() } catch (_: Exception) { }
        var saved = false
        outputFile?.let { file ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && outputUri != null) {
                try {
                    contentResolver.openOutputStream(outputUri!!, "w")?.use { out -> file.inputStream().use { it.copyTo(out) } }
                        ?: throw IllegalStateException("Could not write recording")
                    val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    contentResolver.update(outputUri!!, values, null, null)
                    file.delete()
                    saved = true
                } catch (_: Exception) { contentResolver.delete(outputUri!!, null, null) }
            } else {
                saved = file.exists() && file.length() > 0
            }
        }
        sendStatus(if (saved) "Recording saved in Movies/Vesper" else "Recording stopped; no playable file was saved")
        started = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Vesper screen recording", NotificationManager.IMPORTANCE_LOW))
        }
    }

    override fun onDestroy() { if (started || recorder != null) stopRecording(); super.onDestroy() }

    companion object {
        const val ACTION_START = "os.vesper.launcher.RECORD_START"
        const val ACTION_STOP = "os.vesper.launcher.RECORD_STOP"
        const val ACTION_STATUS = "os.vesper.launcher.RECORD_STATUS"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_STATUS = "status"
        private const val CHANNEL = "vesper_recording"
        private const val NOTIFICATION_ID = 2402
        private const val RESULT_OK = -1
    }
}

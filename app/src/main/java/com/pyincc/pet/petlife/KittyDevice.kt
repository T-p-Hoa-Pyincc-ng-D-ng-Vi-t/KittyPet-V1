package com.pyincc.pet.petlife

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import com.pyincc.pet.voice.KittyCommand

/**
 * Việc trên máy của bản iPhone 0.5.6 (PetController.perform, PetLookup.play, PetShake, PetMusic), làm bằng API Android
 * mà app thường được dùng, không xin thêm quyền (26/12/2026, chủ dự án: "chuyển qua build repo android y như bản iphone").
 *
 * - Mở app khác hoặc trang web; mở Cài đặt của app.
 * - Đèn pin: CameraManager.setTorchMode (không cần quyền Camera).
 * - Độ sáng: chỉ độ sáng cửa sổ của app (không đổi cài đặt hệ thống, rời app là trả lại).
 * - Đoạn nghe thử 30 giây (iTunes): MediaPlayer, chỉ khi app đang mở.
 * - Lắc máy (gia tốc kế), pin và sạc (tin pin hệ thống), có nhạc từ app khác (AudioManager.isMusicActive):
 *   chỉ đọc lúc app đang mở; không đọc tên bài của app khác (PROJECT_LOCK: không đọc thông báo của app khác).
 */
class KittyDevice(private val context: Context) {
    private val tag = "KittyDevice"
    private var player: MediaPlayer? = null
    private var savedBrightness: Float? = null
    private var shakeListener: SensorEventListener? = null

    private fun activity(): Activity? {
        var c: Context? = context
        while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
        return null
    }

    /** Mở app (theo tên gói) hoặc trang web. false = không mở được. */
    fun open(link: KittyCommand.OpenLink): Boolean {
        val pm = context.packageManager
        val intent = link.packageName?.let { pm.getLaunchIntentForPackage(it) }
            ?: link.category?.let { Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, it) }
            ?: Intent(Intent.ACTION_VIEW, Uri.parse(link.web))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent); Log.i(tag, "openLink name=${link.name} ok=yes"); true
        } catch (_: ActivityNotFoundException) {
            // App nhạc/mail mặc định không có thì mở trang web.
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.web)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .isSuccess.also { Log.i(tag, "openLink name=${link.name} web ok=$it") }
        } catch (e: Exception) {
            Log.w(tag, "openLink name=${link.name} ok=no ${e.javaClass.simpleName}"); false
        }
    }

    fun openAppSettings(): Boolean = runCatching {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    /** Bật/tắt đèn pin. false = máy không có đèn pin hoặc đang bận (ví dụ app Camera đang mở). */
    fun torch(on: Boolean): Boolean = runCatching {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            ?: return false
        manager.setTorchMode(id, on)
        true
    }.getOrDefault(false)

    private fun window() = activity()?.window

    /** Tăng hoặc giảm 25% độ sáng cửa sổ của app (như bản iPhone, từ 5% đến 100%). */
    fun brightness(up: Boolean) {
        val w = window() ?: return
        val attrs = w.attributes
        val current = if (attrs.screenBrightness >= 0f) attrs.screenBrightness else systemBrightness()
        attrs.screenBrightness = (current + if (up) .25f else -.25f).coerceIn(.05f, 1f)
        w.attributes = attrs
    }

    private fun systemBrightness(): Float = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    }.getOrDefault(.5f)

    /** "Tắt màn hình": Android không cho app thường tắt màn hình. Giảm sáng thấp nhất; máy tự khóa theo cài đặt. */
    fun dim() {
        val w = window() ?: return
        val attrs = w.attributes
        if (savedBrightness == null) savedBrightness = attrs.screenBrightness
        attrs.screenBrightness = 0.01f
        w.attributes = attrs
        w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Trả lại độ sáng như trước khi Kitty chỉnh (rời app hoặc Sen chạm lúc tối màn hình). */
    fun restoreBrightness() {
        val w = window() ?: return
        val attrs = w.attributes
        attrs.screenBrightness = savedBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        savedBrightness = null
        w.attributes = attrs
    }

    // MARK: Đoạn nghe thử

    val playing: Boolean get() = player != null

    fun play(url: String, onEnded: () -> Unit, onFailed: () -> Unit) {
        stopSong()
        val mp = MediaPlayer()
        player = mp
        runCatching {
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            mp.setDataSource(url)
            mp.setOnPreparedListener { if (player === it) { it.start(); Log.i(tag, "song play=started") } }
            mp.setOnCompletionListener { if (player === it) { stopSong(); Log.i(tag, "song play=ended"); onEnded() } }
            mp.setOnErrorListener { p, _, _ -> if (player === p) { stopSong(); onFailed() }; true }
            mp.prepareAsync()
        }.onFailure { stopSong(); onFailed() }
    }

    /** Dừng hát (Sen chạm Kitty, bấm Mic, nói câu mới, rời app). */
    fun stopSong() {
        val mp = player ?: return
        player = null
        runCatching { mp.stop() }
        mp.release()
        Log.i(tag, "song play=stopped")
    }

    // MARK: Nhận biết xung quanh (chỉ khi app đang mở)

    /** (đang sạc, phần trăm pin) từ tin pin hệ thống; không đọc được thì null. */
    fun battery(): Pair<Boolean, Int>? = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        charging to (level * 100 / scale)
    }.getOrNull()

    /** App khác đang phát nhạc (không đọc tên bài). */
    fun otherMusicPlaying(): Boolean = !playing && runCatching {
        (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).isMusicActive
    }.getOrDefault(false)

    fun startShake(onShake: () -> Unit) {
        if (shakeListener != null) return
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val counter = KittyShakeCounter()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val g = SensorManager.GRAVITY_EARTH.toDouble()
                if (counter.sample(System.currentTimeMillis(), event.values[0] / g, event.values[1] / g, event.values[2] / g)) onShake()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        shakeListener = listener
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stopShake() {
        val listener = shakeListener ?: return
        shakeListener = null
        (context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.unregisterListener(listener)
    }
}

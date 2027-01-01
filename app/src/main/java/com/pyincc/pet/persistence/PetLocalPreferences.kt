package com.pyincc.pet.persistence

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.pyincc.pet.petlife.HomePetRoutineId
import com.pyincc.pet.petlife.HomePetRoutineState
import com.pyincc.pet.localization.UiLanguage

private val Context.pyinccPetDataStore by preferencesDataStore(name = "pyincc_pet_local")

/**
 * Small local settings store. Secrets and credentials do not belong here.
 * Complex Pet Life records will move to Room behind a repository boundary.
 */
class PetLocalPreferences(private val context: Context) {
    private val snapshotPrefs = context.applicationContext.getSharedPreferences("pyincc_pet_snapshot", Context.MODE_PRIVATE)

    fun loadVoiceEnabled(): Boolean = snapshotPrefs.getBoolean("voice_enabled", true)

    fun saveVoiceEnabled(enabled: Boolean) {
        snapshotPrefs.edit().putBoolean("voice_enabled", enabled).apply()
    }

    fun loadUiLanguage(): UiLanguage = snapshotPrefs.getString("ui_language", null)
        ?.let { UiLanguage.fromTag(it) } ?: UiLanguage.fromDevice()

    fun saveUiLanguage(language: UiLanguage) {
        snapshotPrefs.edit().putString("ui_language", language.tag).apply()
    }

    /** Voice: cài đặt dùng chung, giữ cho mọi lần mở. */
    fun loadVoiceSetting(): Boolean =
        MicLaunchPolicy.initialEnabled(if (snapshotPrefs.contains("voice_setting")) snapshotPrefs.getBoolean("voice_setting", true) else null)

    fun saveVoiceSetting(enabled: Boolean) {
        snapshotPrefs.edit().putBoolean("voice_setting", enabled).apply()
    }

    /** Mic: cài đặt dùng chung, giữ cho mọi lần mở. BẬT = sẵn sàng, không tự ghi âm. */
    fun loadMicSetting(): Boolean =
        MicLaunchPolicy.initialEnabled(if (snapshotPrefs.contains("mic_setting")) snapshotPrefs.getBoolean("mic_setting", true) else null)

    fun saveMicSetting(enabled: Boolean) {
        snapshotPrefs.edit().putBoolean("mic_setting", enabled).apply()
    }

    /** 28/12/2026 (như iPhone 0.5.7 bỏ toàn bộ Noel): xóa danh sách đồ Noel đặt trong phòng của bản cũ. */
    fun clearOldNoelDecor() {
        if (snapshotPrefs.contains("noel_decor_shown")) snapshotPrefs.edit().remove("noel_decor_shown").apply()
    }

    /** 28/12/2026: phụ kiện phòng 3D người dùng đã tắt (id trong Room3dDecor); mặc định không tắt món nào. */
    fun loadHiddenRoomDecor(): Set<String> = snapshotPrefs.getStringSet("room3d_hidden_decor", null)?.toSet() ?: emptySet()

    fun saveHiddenRoomDecor(ids: Set<String>) {
        snapshotPrefs.edit().putStringSet("room3d_hidden_decor", ids.toSet()).apply()
    }

    /** Màu phòng Home người dùng chọn (tên HomeRoomTheme, 17/12/2026); null = phòng tím mặc định. */
    fun loadHomeRoomTheme(): String? = snapshotPrefs.getString("home_room_theme", null)

    fun saveHomeRoomTheme(name: String) {
        snapshotPrefs.edit().putString("home_room_theme", name).apply()
    }

    /**
     * Đã chuyển sang phòng mặc định của mèo hồng một lần chưa. 18/12/2026 đổi khóa sang phòng mèo hồng mới,
     * để máy đã mở bản trước cũng thấy phòng mới một lần.
     */
    /** Pet và skin ở Home, dạng "<pet>:<skin>" (18/12/2026, Bước 2). Chưa chọn thì là Pet 1 skin gốc. */
    fun loadHomePet(): com.pyincc.pet.render3d.PetModels.Choice =
        com.pyincc.pet.render3d.PetModels.parse(snapshotPrefs.getString("home_pet", null))

    fun saveHomePet(choice: com.pyincc.pet.render3d.PetModels.Choice) {
        snapshotPrefs.edit().putString("home_pet", choice.key).apply()
    }

    fun loadPinkRoomApplied(): Boolean = snapshotPrefs.getBoolean("kitty_room_for_pet2", false)

    fun savePinkRoomApplied() {
        snapshotPrefs.edit().putBoolean("kitty_room_for_pet2", true).apply()
    }

    /**
     * 01/01/2027 (Version 1 bước V4, "dùng Home Tết cho tất cả phiên bản Home 1"): đã đưa máy về Phòng Tết một lần
     * chưa. Khóa mới để máy đã mở bản trước (phòng mèo hồng) cũng vào Phòng Tết một lần.
     */
    fun loadTetRoomApplied(): Boolean = snapshotPrefs.getBoolean("tet_room_v1", false)

    fun saveTetRoomApplied() {
        snapshotPrefs.edit().putBoolean("tet_room_v1", true).apply()
    }

    /** Nhóm động tác lần ra ngoài trước, để lần sau chọn nhóm khác. */
    fun loadOuthomeEntranceGroup(): Int? =
        if (snapshotPrefs.contains("outhome_entrance_group")) snapshotPrefs.getInt("outhome_entrance_group", 0) else null

    fun saveOuthomeEntranceGroup(group: Int) {
        snapshotPrefs.edit().putInt("outhome_entrance_group", group).apply()
    }

    /** Chỗ người dùng kéo Pet ngoài Home tới lần trước (px), để lần ra ngoài sau đứng đúng chỗ đó. */
    fun loadOuthomeSpot(): Pair<Int, Int>? =
        if (snapshotPrefs.contains("outhome_spot_x") && snapshotPrefs.contains("outhome_spot_y"))
            snapshotPrefs.getInt("outhome_spot_x", 0) to snapshotPrefs.getInt("outhome_spot_y", 0) else null

    fun saveOuthomeSpot(x: Int, y: Int) {
        snapshotPrefs.edit().putInt("outhome_spot_x", x).putInt("outhome_spot_y", y).apply()
    }

    fun shouldAskInitialMicrophonePermission(): Boolean =
        !snapshotPrefs.getBoolean("initial_microphone_permission_asked", false)

    fun markInitialMicrophonePermissionAsked() {
        snapshotPrefs.edit().putBoolean("initial_microphone_permission_asked", true).apply()
    }

    fun loadPet(petId: com.pyincc.pet.core.PetId, nowMs: Long): com.pyincc.pet.petlife.PetDailyState =
        com.pyincc.pet.petlife.PetSnapshotCodec.decode(snapshotPrefs.getString("snapshot", null), petId)
            ?: com.pyincc.pet.petlife.PetDailyState(petId, lastInteractionAtMs = nowMs)

    fun savePet(state: com.pyincc.pet.petlife.PetDailyState) {
        snapshotPrefs.edit().putString("snapshot", com.pyincc.pet.petlife.PetSnapshotCodec.encode(state)).apply()
    }

    fun loadPetPresence(): com.pyincc.pet.presence.PetPresence =
        snapshotPrefs.getString("pet_presence", null)?.let {
            runCatching { com.pyincc.pet.presence.PetPresence.valueOf(it) }.getOrNull()
        } ?: com.pyincc.pet.presence.PetPresence.HOME

    fun savePetPresence(presence: com.pyincc.pet.presence.PetPresence) {
        snapshotPrefs.edit().putString("pet_presence", presence.name).apply()
    }

    fun loadPendingOutsideRequest(): Boolean = snapshotPrefs.getBoolean("pet_presence_pending", false)

    fun savePendingOutsideRequest(pending: Boolean) {
        snapshotPrefs.edit().putBoolean("pet_presence_pending", pending).apply()
    }

    /** Câu chào khi mở Home (21/12/2026): ngày, số lần mở trong ngày, câu vừa nói. */
    fun loadHomeGreetingState(): com.pyincc.pet.petlife.HomeGreetingState? {
        val day = snapshotPrefs.getString("home_greeting_day", null) ?: return null
        return com.pyincc.pet.petlife.HomeGreetingState(day, snapshotPrefs.getInt("home_greeting_opens", 0),
            snapshotPrefs.getString("home_greeting_last", null))
    }

    private var lastSavedGreeting: com.pyincc.pet.petlife.HomeGreetingState? = null

    fun saveHomeGreetingState(state: com.pyincc.pet.petlife.HomeGreetingState) {
        if (state == lastSavedGreeting) return
        lastSavedGreeting = state
        snapshotPrefs.edit().putString("home_greeting_day", state.day).putInt("home_greeting_opens", state.opensToday)
            .putString("home_greeting_last", state.lastLineId).apply()
    }

    /** Bước 6b: mức đồ họa cao trên máy mạnh, mặc định bật; người dùng tắt trong Cài đặt. */
    fun loadHighGraphics(): Boolean = snapshotPrefs.getBoolean("pet_high_graphics", true)

    fun saveHighGraphics(enabled: Boolean) {
        snapshotPrefs.edit().putBoolean("pet_high_graphics", enabled).apply()
    }

    fun loadPetName(): String = snapshotPrefs.getString("pet_name", "Kitty béo") ?: "Kitty béo"

    fun savePetName(name: String) {
        snapshotPrefs.edit().putString("pet_name", name.trim().ifBlank { "Kitty béo" }).apply()
    }

    fun loadHomePetRoutineState(): HomePetRoutineState? {
        val started = snapshotPrefs.getLong("home_routine_started", Long.MIN_VALUE)
        val order = snapshotPrefs.getString("home_routine_order", null)
            ?.split(',')
            ?.mapNotNull { value -> runCatching { HomePetRoutineId.valueOf(value) }.getOrNull() }
            ?: return null
        if (started == Long.MIN_VALUE || order.isEmpty() || order.distinct().size != order.size) return null
        return HomePetRoutineState(started, order, snapshotPrefs.getInt("home_routine_cursor", 0))
    }

    private var lastSavedRoutine: HomePetRoutineState? = null

    fun saveHomePetRoutineState(state: HomePetRoutineState) {
        if (state == lastSavedRoutine) return
        lastSavedRoutine = state
        snapshotPrefs.edit()
            .putLong("home_routine_started", state.startedAtMs)
            .putString("home_routine_order", state.order.joinToString(",") { it.name })
            .putInt("home_routine_cursor", state.cursor)
            .apply()
    }

    // 26/12/2026 (chủ dự án: "chuyển qua build repo android y như bản iphone"): phần của bản iPhone 0.5.6.
    // Đồ cho mèo đang mặc (mặc định không đeo gì; Sen chọn trong Store hoặc nói "Kitty đeo kính râm"; 28/12/2026 bỏ mũ Noel).
    fun loadPetWear(): String = snapshotPrefs.getString("pet_wear", "") ?: ""

    fun savePetWear(raw: String) {
        snapshotPrefs.edit().putString("pet_wear", raw).apply()
    }

    /** Cách gọi chủ, giới tính, tuổi, cờ lời chào lần đầu ([com.pyincc.pet.petlife.KittyAddress]). Chỉ trên máy. */
    fun kittyAddressStore(): com.pyincc.pet.petlife.KittyAddress.Store = object : com.pyincc.pet.petlife.KittyAddress.Store {
        override fun getString(key: String) = snapshotPrefs.getString(key, null)
        override fun putString(key: String, value: String?) {
            snapshotPrefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
        }
        override fun getBoolean(key: String) = snapshotPrefs.getBoolean(key, false)
        override fun putBoolean(key: String, value: Boolean) { snapshotPrefs.edit().putBoolean(key, value).apply() }
    }

    /**
     * Trí nhớ của Kitty ([com.pyincc.pet.learning.KittyMemory]): một file JSON trong thư mục không sao lưu của app
     * (như bản iPhone: không sao lưu iCloud), không gửi đi đâu.
     */
    private val kittyMemoryFile get() = java.io.File(context.noBackupFilesDir, "kitty_memory.json")

    fun loadKittyMemory(): String? = runCatching { kittyMemoryFile.takeIf { it.exists() }?.readText() }.getOrNull()

    fun saveKittyMemory(json: String) {
        runCatching {
            val tmp = java.io.File(context.noBackupFilesDir, "kitty_memory.json.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(kittyMemoryFile)) { kittyMemoryFile.writeText(json); tmp.delete() }
        }
    }

    /** Lần cuối Sen rời app (để Kitty mừng khi Sen quay lại sau hơn 3 tiếng). */
    fun loadLastSeenMs(): Long = snapshotPrefs.getLong("kitty_last_seen", 0L)

    fun saveLastSeenMs(value: Long) {
        snapshotPrefs.edit().putLong("kitty_last_seen", value).apply()
    }

    /** Ngày Kitty đã ngáp buổi tối (một lần mỗi tối, 21–23 giờ). */
    fun loadYawnDay(): String = snapshotPrefs.getString("kitty_yawn_day", "") ?: ""

    fun saveYawnDay(day: String) {
        snapshotPrefs.edit().putString("kitty_yawn_day", day).apply()
    }

    /** "Tự chơi": rảnh thì Kitty tự làm động tác, lâu không chơi thì buồn chán (mặc định bật, như bản iPhone). */
    fun loadAutoPlay(): Boolean = snapshotPrefs.getBoolean("kitty_auto_play", true)

    fun saveAutoPlay(enabled: Boolean) {
        snapshotPrefs.edit().putBoolean("kitty_auto_play", enabled).apply()
    }

    /** Ngày Kitty đã chào bằng điều đã học (lần mở đầu tiên trong ngày). */
    fun loadLearnedGreetingDay(): String = snapshotPrefs.getString("kitty_learned_greeting_day", "") ?: ""

    fun saveLearnedGreetingDay(day: String) {
        snapshotPrefs.edit().putString("kitty_learned_greeting_day", day).apply()
    }

    private val voiceEnabled = booleanPreferencesKey("voice_enabled")

    val settings: Flow<LocalSettings> = context.pyinccPetDataStore.data.map { p ->
        LocalSettings(
            voiceEnabled = p[voiceEnabled] ?: true
        )
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        context.pyinccPetDataStore.edit { it[voiceEnabled] = enabled }
    }
}

data class LocalSettings(
    val voiceEnabled: Boolean
)

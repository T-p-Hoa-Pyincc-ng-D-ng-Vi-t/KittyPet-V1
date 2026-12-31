package com.pyincc.pet.ai

/**
 * Plugin = phần tải thêm mà chỉ PyinccCore AI ([PetCoreAiOrchestrator]) được gọi (Bước 5, 18/12/2026).
 *
 * Bản V1 chưa cài sẵn plugin nào và app không tự tải gì. Khi có plugin (mô-đun hiểu câu, Pet mới, skin mới), mỗi plugin
 * ghi rõ tên, dung lượng, giấy phép, nơi lưu, và gỡ được. Plugin tốn phí không bao giờ được gọi.
 * Chỉ gọi khi người dùng đã bật nó và phần có sẵn không trả lời được; thiếu plugin thì Pet vẫn chạy bằng phần có sẵn.
 */
data class PetPlugin(
    val id: String,
    val name: String,
    val kind: Kind,
    val sizeBytes: Long,
    val license: String,
    val storage: String,
    val installed: Boolean = false,
    val enabled: Boolean = false,
    val costsMoney: Boolean = false,
) {
    enum class Kind { SENTENCE_UNDERSTANDING, PET_MODEL, PET_SKIN }

    /** Được gọi khi: đã cài, người dùng đã bật, miễn phí, và có đủ thông tin để người dùng biết nó là gì. */
    val usable: Boolean get() = installed && enabled && !costsMoney &&
        name.isNotBlank() && license.isNotBlank() && storage.isNotBlank() && sizeBytes > 0
}

class PetPluginRegistry(plugins: List<PetPlugin> = emptyList()) {
    private val items = LinkedHashMap<String, PetPlugin>().apply { plugins.forEach { put(it.id, it) } }

    @Synchronized fun all(): List<PetPlugin> = items.values.toList()
    @Synchronized fun usable(kind: PetPlugin.Kind): PetPlugin? = items.values.firstOrNull { it.kind == kind && it.usable }

    /** Bật/tắt chỉ theo lời người dùng; plugin tốn phí không bật được. */
    @Synchronized fun setEnabled(id: String, enabled: Boolean): Boolean {
        val plugin = items[id] ?: return false
        if (enabled && (plugin.costsMoney || !plugin.installed)) return false
        items[id] = plugin.copy(enabled = enabled)
        return true
    }

    /** Gỡ: plugin không còn được gọi nữa. Việc xóa file nằm ở nơi lưu của plugin. */
    @Synchronized fun uninstall(id: String): Boolean {
        val plugin = items[id] ?: return false
        items[id] = plugin.copy(installed = false, enabled = false)
        return true
    }
}

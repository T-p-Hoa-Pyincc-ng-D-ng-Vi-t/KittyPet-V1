package com.pyincc.pet.render3d

/**
 * Một bản app cho mọi Pet (18/12/2026). Mỗi Pet là một thư mục `assets/pets/<tên>/` gồm `model.glb`
 * (chung bộ xương 23 khớp, chung tên clip), ảnh skin `skins/<skin>.webp` và ảnh tĩnh `portrait-<skin>.webp`.
 * Trang 3D nhận tên Pet qua `#pet=<tên>` và skin qua trạng thái gửi mỗi khung; đổi skin không tải lại GLB.
 * Thêm Pet mới: chép thư mục vào assets/pets rồi thêm một dòng ở [all].
 */
object PetModels {
    /** Một lựa chọn trong hộp Trang trí: Pet nào, mặc skin nào. Skin [ORIGINAL] là ảnh màu có sẵn trong model.glb. */
    data class Skin(val id: String, val displayName: String)
    /** [sleepFace]: lúc ngủ dùng ảnh màu mắt nhắm `skins/sleep.webp` (không chọn được ở Trang trí), giống Pet 2D cũ. */
    data class Model(val id: String, val skins: List<Skin>, val sleepFace: Boolean = false)
    data class Choice(val petId: String, val skin: String) {
        val key: String get() = "$petId:$skin"
    }

    const val ORIGINAL = "original"
    const val SLEEP_FACE = "sleep"
    /** Bước 2 (18/12/2026, chủ dự án: "Tab home render lại dùng bản pet1 có chức năng skin"): Home mặc định Pet 1. */
    const val DEFAULT_ID = "pet1"
    val all = listOf(
        // 19/12/2026 chủ dự án: bỏ skin lông hồng của Pet 1, trở về nguyên mẫu.
        // 01/01/2027: tên hiện "Mèo Cam" theo lời chủ dự án 31/12 ("mặc định mèo Cam tên mới của glb mới build").
        Model("pet1", listOf(Skin(ORIGINAL, "Mèo Cam")), sleepFace = true),
        Model("kitty", listOf(Skin(ORIGINAL, "Mèo hồng nơ")), sleepFace = true),
    )
    val DEFAULT = Choice(DEFAULT_ID, ORIGINAL)
    /** Mọi lựa chọn theo thứ tự hiện trong hộp Trang trí. */
    val choices: List<Pair<Choice, String>> = all.flatMap { m -> m.skins.map { Choice(m.id, it.id) to it.displayName } }

    private fun model(id: String?) = all.firstOrNull { it.id == id }
    fun safeId(id: String?): String = model(id)?.id ?: DEFAULT_ID
    fun choice(petId: String?, skin: String?): Choice {
        val m = model(petId) ?: return DEFAULT
        return Choice(m.id, m.skins.firstOrNull { it.id == skin }?.id ?: ORIGINAL)
    }
    /** Đọc lại lựa chọn đã lưu dạng "<pet>:<skin>"; sai hoặc trống thì về mặc định. */
    fun parse(key: String?): Choice = key?.split(':')?.takeIf { it.size == 2 }?.let { choice(it[0], it[1]) } ?: DEFAULT
    fun label(choice: Choice): String = choices.firstOrNull { it.first == choice }?.second ?: choices.first().second

    fun assetPath(id: String?): String = "pets/${safeId(id)}/model.glb"
    fun skinTexturePath(choice: Choice): String? =
        if (choice.skin == ORIGINAL) null else "pets/${choice.petId}/skins/${choice.skin}.webp"
    /** Ảnh màu gửi cho trang 3D: lúc ngủ, Pet có [Model.sleepFace] dùng ảnh mắt nhắm. */
    fun skinFor(choice: Choice, sleeping: Boolean): String =
        if (sleeping && model(choice.petId)?.sleepFace == true) SLEEP_FACE else choice.skin
    fun portraitPath(choice: Choice): String = "pets/${choice.petId}/portrait-${choice.skin}.webp"

    /** File WebView được phép đọc: model.glb và ảnh skin của Pet có trong danh sách, không gì khác. */
    private val webAssets: Set<String> = all.flatMap { m ->
        listOf("/assets/pets/${m.id}/model.glb") + m.skins.filter { it.id != ORIGINAL }.map { "/assets/pets/${m.id}/skins/${it.id}.webp" } +
            listOfNotNull(if (m.sleepFace) "/assets/pets/${m.id}/skins/$SLEEP_FACE.webp" else null)
    }.toSet()
    fun isPetAssetRequest(path: String?): Boolean = path != null && path in webAssets
    /** Phần sau dấu # của trang 3D: "cpu" khi chạy renderer tương thích, "hq" khi bật mức đồ họa cao (Bước 6b), luôn kèm tên Pet. */
    fun pageHash(id: String?, compatibility: Boolean, highQuality: Boolean = false): String =
        "#" + listOfNotNull(if (compatibility) "cpu" else null, if (highQuality && !compatibility) "hq" else null,
            "pet=${safeId(id)}").joinToString("&")
}

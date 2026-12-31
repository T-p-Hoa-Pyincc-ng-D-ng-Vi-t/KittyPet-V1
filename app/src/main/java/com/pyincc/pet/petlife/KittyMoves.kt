package com.pyincc.pet.petlife

/**
 * Động tác của bản iPhone 0.5.6 (nhánh ios-demo, ios/KittyPet/PetClips.swift), đưa sang Android ngày 26/12/2026
 * (chủ dự án: "chuyển qua build repo android y như bản iphone, giữ nhánh ịphone lại").
 *
 * Đây chỉ là tên gọi và câu nói của từng động tác. Thân Pet vẫn chạy bằng một đường duy nhất: [PetAnimation] →
 * PetAnimationPresentationPolicy → clip trong model.glb (PROJECT_LOCK: một đường PetAction, không thêm engine).
 */
enum class KittyMove(val title: String, val animation: PetAnimation, val effect: String, private val lineList: List<String>) {
    HELLO("Chào", PetAnimation.PLAYFUL, "♡", listOf("Chào Sen! {pet} ở đây nè!", "Xin chào, Sen ơi!")),
    CLAP("Vỗ tay", PetAnimation.CLAPPING, "✦", listOf("Hoan hô Sen! Giỏi quá!", "Vỗ tay nào, vui quá đi!")),
    LAUGH("Cười", PetAnimation.HAPPY, "✦", listOf("Hi hi hi, vui ghê!", "Ha ha, buồn cười quá Sen ơi!")),
    DANCE("Nhảy múa", PetAnimation.DANCING, "♪", listOf("Nhạc lên nào! {pet} nhảy đây!", "Lắc lư theo nhịp nè Sen!")),
    BALLET("Múa ba lê", PetAnimation.BALLET, "♪", listOf("{pet} múa ba lê cho Sen xem nha.", "Kiễng chân, xoay một vòng nè!")),
    ANGRY("Giận dỗi", PetAnimation.SULKING, "💢", listOf("Hứ! {pet} giận rồi đó nha!", "Hừm, Sen không chơi với tớ, tớ giận!")),
    CRY("Khóc nhè", PetAnimation.CRYING, "💧", listOf("Huhu… {pet} buồn quá Sen ơi…", "Oa oa, Sen dỗ tớ đi mà…")),
    THINK("Suy nghĩ", PetAnimation.THINKING, "💡", listOf("Để {pet} nghĩ xem nào…", "Hmm, khó ghê ta…")),
    STRETCH("Vươn vai", PetAnimation.STRETCHING, "", listOf("Vươn vai một cái cho khỏe nè!", "Oáp, duỗi người thôi!")),
    WALK("Đi dạo", PetAnimation.WALKING_AROUND, "", listOf("{pet} đi dạo một vòng nha.", "Tung tăng đi dạo nè!")),
    SIT("Ngồi", PetAnimation.SITTING, "", listOf("{pet} ngồi ngoan đây.", "Ngồi xuống nghỉ một chút nha.")),
    EAT("Ăn", PetAnimation.EATING, "🐟", listOf("Măm măm, ngon quá!", "{pet} ăn cá đây, cảm ơn Sen!")),
    LIE("Nằm ngửa", PetAnimation.LYING, "", listOf("Nằm ngửa phơi bụng nè, mát ghê!", "{pet} lăn ra nằm một chút nha.")),
    SLEEP("Ngủ", PetAnimation.SLEEP, "z", listOf("{pet} buồn ngủ rồi, ngủ một lát nha.", "Oáp… chúc Sen ngủ ngon.")),
    SORRY("Xin lỗi", PetAnimation.APOLOGIZING, "", listOf("{pet} xin lỗi Sen nhé.", "Tớ sai rồi, Sen bỏ qua nha.")),
    THANKS("Cảm ơn", PetAnimation.THANKING, "♡", listOf("Cảm ơn Sen nhiều lắm!", "{pet} thương Sen nhất!")),
    GROOVE("Nhún theo nhạc", PetAnimation.GROOVING, "♪", listOf("Nhạc hay quá, {pet} nhún theo nè!")),
    EXCITED("Mừng rỡ", PetAnimation.EXCITED, "♡", listOf("Sen về rồi! {pet} nhớ Sen ghê luôn!", "A, Sen đây rồi! {pet} chờ Sen mãi!")),
    SHY("Ngại ngùng", PetAnimation.SHY, "♡", listOf("Hì… Sen khen làm {pet} ngại quá à.", "Ơ… {pet} đỏ mặt rồi nè.")),
    SURPRISED("Ngạc nhiên", PetAnimation.SURPRISED, "✦", listOf("Ồ! Thật hả Sen?", "Wow, bất ngờ ghê!")),
    YAWN("Ngáp", PetAnimation.YAWNING, "z", listOf("Oáp… khuya rồi, Sen nhớ ngủ sớm nha.", "Oáp… {pet} hơi buồn ngủ rồi.")),
    BORED("Buồn chán", PetAnimation.BORED, "", listOf("Sen ơi, chơi với {pet} chút đi mà…", "Buồn thiu… Sen bận hả?")),
    DIZZY("Chóng mặt", PetAnimation.DIZZY, "✦", listOf("Ui ui, Sen lắc máy làm {pet} chóng mặt quá!", "Trời đất quay cuồng… nhẹ tay thôi Sen ơi!")),
    TIRED("Mệt", PetAnimation.TIRED, "z", listOf("Pin còn ít rồi, {pet} mệt quá. Sen cắm sạc cho máy nha.", "{pet} đói pin rồi Sen ơi, sạc giúp tớ nha.")),
    ;

    /** Mã lưu trong trí nhớ, cùng tên với bản iPhone (rawValue). */
    val id: String get() = name.lowercase()

    fun lines(pet: String): List<String> = lineList.map { it.replace("{pet}", pet) }

    companion object {
        fun of(id: String?): KittyMove? = values().firstOrNull { it.id == id }

        /** Động tác Pet tự làm khi rảnh (bản iPhone: idlePool). */
        val idlePool = listOf(STRETCH, THINK, WALK, SIT, LIE, LAUGH)
    }
}

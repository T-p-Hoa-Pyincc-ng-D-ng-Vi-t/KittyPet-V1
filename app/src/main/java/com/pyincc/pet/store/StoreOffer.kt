package com.pyincc.pet.store

/**
 * Những gì Store ở Home cho chọn, theo cấu hình máy (Version 1 bước V5, 01/01/2027).
 *
 * Chủ dự án 31/12/2026 14:46: "build một Store dùng menu icon Store nổi tại home"; "Bản Home cho máy cấu hình thấp /
 * Store chỉ có một background, và phụ kiện"; "Ram 3Gb 1 pet 1 background mặc định và 1 background khách có sẵn trong
 * Store"; "Version 1 có Home hiện tại sẽ dùng Home Tết cho tất cả phiên bản Home 1 hiện tại"; "mặc định mèo Cam".
 * 01/01/2027 chủ dự án chọn phòng có sẵn trong Store bản 3 GB: "Phòng ngủ xanh bạc hà".
 *
 * 01/01/2027 chủ dự án về bản 6 GB: "Bản 6GB có 2 phòng bất kỳ trong Store.và có pet hồng". Claude chọn hai phòng:
 * Phòng ngủ xanh bạc hà (như bản 3 GB) và Phòng mèo hồng (hợp Pet hồng). Bản 6 GB vẽ Phòng mèo hồng bằng phòng 3D thật (bản Home 3D 28/12, b0db724).
 * Chỉ dùng tên (không dùng enum của phần vẽ) để bài thử chạy được không cần Android.
 */
enum class StoreTier { RAM_3GB, RAM_6GB }

data class StoreOfferSet(
    /** Tên [com.pyincc.pet.render3d.HomeRoomTheme], phòng mặc định đứng đầu. */
    val rooms: List<String>,
    /** Khóa Pet "<pet>:<skin>" như [com.pyincc.pet.render3d.PetModels.Choice.key], Pet mặc định đứng đầu. */
    val pets: List<String>,
    /** Trang Phụ kiện (đồ cho mèo) có trong Store. */
    val accessories: Boolean,
    /** Phòng mèo hồng vẽ bằng phòng 3D thật (chỉ bản 6 GB: "6GB sẽ dùng background 3D thât"). */
    val room3d: Boolean = false,
) {
    val defaultRoom: String get() = rooms.first()
    val defaultPet: String get() = pets.first()
    fun offersRoom(name: String?): Boolean = name != null && name in rooms
    fun offersPet(key: String?): Boolean = key != null && key in pets
    /** Có hơn một Pet thì Store mới hiện phần chọn Pet. */
    val showPetPicker: Boolean get() = pets.size > 1
}

object StoreOffer {
    /**
     * Bản máy của APK này, từ BuildConfig.KITTY_STORE_TIER (bước V6: build hai APK 3 GB và 6 GB bằng
     * `-PkittyStoreTier=RAM_6GB`). Tên lạ hay thiếu thì dùng bản 3 GB.
     */
    fun tierOf(name: String?): StoreTier = StoreTier.values().firstOrNull { it.name == name } ?: StoreTier.RAM_3GB

    fun of(tier: StoreTier): StoreOfferSet = when (tier) {
        StoreTier.RAM_3GB -> StoreOfferSet(
            rooms = listOf("TET", "BED_MINT"),
            pets = listOf("pet1:original"),
            accessories = true,
        )
        StoreTier.RAM_6GB -> StoreOfferSet(
            rooms = listOf("TET", "BED_MINT", "KITTY"),
            pets = listOf("pet1:original", "kitty:original"),
            accessories = true,
            room3d = true,
        )
    }

    fun forBuild(tierName: String?): StoreOfferSet = of(tierOf(tierName))

    /** Trang của Store nổi ở Home, đúng thứ tự trong kế hoạch V5. */
    enum class Page(val title: String) { ROOM("Phòng"), DECOR("Trang trí"), ACCESSORY("Phụ kiện") }
}

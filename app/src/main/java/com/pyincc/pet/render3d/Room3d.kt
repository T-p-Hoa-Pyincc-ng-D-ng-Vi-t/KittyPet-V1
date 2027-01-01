package com.pyincc.pet.render3d

/**
 * Phòng Home 3D (28/12/2026, chủ dự án: "quá xấu kết hợp các plugin tạo một không gian Home đẹp nhe 3D có thể gắn
 * các phụ kiện").
 *
 * Phòng mèo hồng dựng lại thành 3D thật bằng Blender (mã dựng lưu ở kho dự án, không trong repo), ánh sáng bake sẵn vào ảnh nên máy yếu vẽ nhẹ.
 * Pet đứng giữa thảm tròn, xoay 360 và zoom thì phòng xoay cùng. Mỗi phụ kiện là một món riêng trong
 * rooms/room.glb (app/src/room3d/assets, chỉ bản 6 GB; vật liệu "Decor_<id>__body"), bật hay tắt trong hộp Trang trí ở Home, miễn phí
 * (17/12/2026: "decor phòng sẽ được thay đổi free"). Đổi màu phòng chỉ thay ảnh tường và sàn, không tải lại phòng.
 */
enum class Room3dDecor(val id: String, val title: String) {
    CAT_TREE("cat_tree", "Trụ cào mèo"),
    CASTLE_BED("castle_bed", "Giường lâu đài"),
    LAMP("lamp", "Tủ đầu giường và đèn ngủ"),
    MUSIC("music", "Máy nhạc"),
    SHELVES("shelves", "Kệ tim, kệ mây và cầu dây"),
    BUNTING("bunting", "Dây cờ và đèn nháy"),
    MOBILE("mobile", "Chuông treo trần"),
    TUNNEL("tunnel", "Ống chui"),
    BOWLS("bowls", "Bát ăn, bát nước"),
    TOYS("toys", "Đồ chơi (len, chuột, tháp bóng)"),
    PLANT("plant", "Cây xanh"),
    TV("tv", "Tivi"),
    ;

    companion object {
        const val ASSET = "rooms/room.glb"

        /** Tên phòng gửi cho trang 3D ("kitty" dùng ảnh có sẵn trong GLB). */
        fun themeId(theme: HomeRoomTheme): String = theme.name.lowercase()

        /** Món đang hiện = mọi món trừ món người dùng đã tắt (mặc định hiện hết). */
        fun shown(hidden: Set<String>): List<Room3dDecor> = values().filter { it.id !in hidden }

        fun ids(items: Collection<Room3dDecor>): List<String> = values().filter { it in items }.map { it.id }

        /**
         * 01/01/2027 Version 1 bước V6 (chủ dự án 31/12: "6GB sẽ dùng background 3D thât", "3Gb background fake 3D đang
         * dùng"): phòng 3D chỉ có ở bản 6 GB, và chỉ khi đang ở Phòng mèo hồng (phòng dựng 3D). Phòng khác vẽ bằng ảnh.
         */
        fun usesRoom3d(storeHasRoom3d: Boolean, theme: HomeRoomTheme): Boolean = storeHasRoom3d && theme == HomeRoomTheme.KITTY

        /** Tên phòng 3D gửi cho trang 3D, hoặc null = không vẽ phòng 3D. */
        fun room3dId(storeHasRoom3d: Boolean, theme: HomeRoomTheme): String? =
            if (usesRoom3d(storeHasRoom3d, theme)) themeId(theme) else null
    }
}

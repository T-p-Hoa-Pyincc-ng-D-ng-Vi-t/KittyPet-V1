package com.pyincc.pet.render3d

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.pyincc.pet.R

/**
 * Màu phòng Home (17/12/2026, chủ dự án: "tạo thêm một home nữa background màu hồng cho nữ", "build apk background noel").
 * Phòng tím, hồng là cùng một căn phòng, chỉ đổi màu tường và đồ tím.
 * 28/12/2026 (chủ dự án: "bỏ chế độ noel và toàn bộ noel"; Android chọn "Chỉ bỏ Noel trước"): bỏ Phòng Noel và tuyết rơi
 * như iPhone 0.5.7; máy đã lưu Phòng Noel thì mở app về phòng mèo hồng ([initial]).
 * Phòng mèo hồng (18/12/2026) là ảnh mới chủ dự án vẽ: cùng tỉ lệ 9:16, thảm tròn giữa sàn chỗ Pet đứng.
 */
enum class HomeRoomTheme(val title: String, val art: Int) {
    // 18/12/2026, chủ dự án gửi ảnh phòng mới sau câu "không render edit được background nào mới à có kiểu xài mãi".
    KITTY("Phòng mèo hồng", R.drawable.bg_room_cat),
    LAVENDER("Phòng tím", R.drawable.bg_room_full),
    PINK("Phòng hồng", R.drawable.bg_room_pink),
    // 29/12/2026 (chủ dự án: "tạo background home Mừng tết dương lịch", chọn "Mẫu vàng", "Làm cả hai"): Phòng Tết như iPhone,
    // phòng mèo hồng thêm bóng 2027 và dây cờ "CHÚC MỪNG NĂM MỚI", thảm giữ nguyên; người dùng tự chọn, không tự bật theo ngày.
    // 31/12/2026 (chủ dự án: "tết lên treo thêm pháo đỏ đỏ cho đẹp"): thêm hai dây pháo đỏ treo hai bên tường.
    TET("Phòng Tết", R.drawable.bg_room_tet),
    // 30/12/2026 (chủ dự án: "tạo thêm một phòng nữa loại phòng ngủ màu sắc khác", rồi chọn "Làm ảnh giả 3D"):
    // phòng ngủ là ảnh phòng chụp từ cảnh dựng 3D bằng Blender, đúng góc nhìn của Pet, Kitty 3D đứng giữa thảm.
    BED_NIGHT("Phòng ngủ xanh đêm", R.drawable.bg_bedroom_night),
    BED_MINT("Phòng ngủ xanh bạc hà", R.drawable.bg_bedroom_mint),
    BED_PEACH("Phòng ngủ cam đào", R.drawable.bg_bedroom_peach),
    ;

    companion object {
        fun fromName(name: String?): HomeRoomTheme = values().firstOrNull { it.name == name } ?: TET

        /**
         * Phòng lúc mở app (17/12/2026, chủ dự án: "Phòng background hồng cho nữ"; 18/12 thêm phòng mèo hồng;
         * 01/01/2027 bản 1 đổi phòng mặc định sang Phòng Tết, xem [DEFAULT]).
         */
        fun initial(saved: String?, tetRoomApplied: Boolean): HomeRoomTheme =
            if (!tetRoomApplied) DEFAULT else values().firstOrNull { it.name == saved } ?: DEFAULT

        /**
         * 01/01/2027, Version 1 bước V4 (chủ dự án 31/12/2026: "Version 1 có Home hiện tại sẽ dùng Home Tết cho tất cả
         * phiên bản Home 1 hiện tại"): Phòng Tết là phòng mặc định. Lần đầu mở bản 1 thì vào Phòng Tết, kể cả máy đã
         * chọn phòng khác trước đó; sau lần đó phòng người dùng chọn trong hộp Trang trí được giữ ("decor phòng sẽ được
         * thay đổi free"). Phòng đã lưu không còn (như Phòng Noel) thì về Phòng Tết.
         */
        val DEFAULT: HomeRoomTheme = TET
    }
}

/** Static room art; pictured props do not grant store entitlements. */
@Composable
fun RoomBackdrop(modifier: Modifier = Modifier, theme: HomeRoomTheme = HomeRoomTheme.DEFAULT) {
    Image(painterResource(theme.art),
        contentDescription = "Phòng pastel: góc nghỉ, góc chơi, khay ăn uống và sàn trống",
        modifier = modifier.fillMaxSize().testTag("home_room_background"),
        alignment = Alignment.BottomCenter,
        contentScale = ContentScale.Fit)
}

/** Background and transparent Pet share the same portrait transform, including cropping. */
@Composable
internal fun HomeRoomStage(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val portrait = maxHeight >= maxWidth
        val width = if (portrait) maxOf(maxWidth, maxHeight * HomeSceneLayout.ROOM_ASPECT)
            else minOf(maxWidth, maxHeight * HomeSceneLayout.ROOM_ASPECT)
        val height = width / HomeSceneLayout.ROOM_ASPECT
        androidx.compose.foundation.layout.Box(
            Modifier.align(Alignment.BottomCenter).requiredSize(width, height)
        ) { content() }
    }
}

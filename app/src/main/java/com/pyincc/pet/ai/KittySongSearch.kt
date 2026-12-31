package com.pyincc.pet.ai

import com.pyincc.pet.voice.KittyText
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tìm bài hát như bản iPhone 0.5.0 (ios/KittyPet/PetLookup.swift; chủ dự án 24/12/2026: "Kỹ năng của pet không chỉ là voice
 * nó dùng api để tra cứu thông tin, bài hát và nó hát được voice thật"). Đưa sang Android 26/12/2026.
 *
 * iTunes Search API của Apple: miễn phí, không cần key, cho tên bài, ca sĩ và đoạn nghe thử 30 giây bằng giọng hát thật của
 * ca sĩ. Đây không phải giọng của Kitty. Tìm ở kho Việt Nam trước, không có thì kho quốc tế. Không có mạng hay không thấy
 * bài thì trả null, Kitty trả lời như cũ. Không key, không máy chủ riêng, không tốn phí.
 */
object KittySongSearch {
    data class Song(val title: String, val artist: String, val preview: String)

    fun url(query: String, country: String): String =
        "https://itunes.apple.com/search?media=music&entity=song&limit=3&country=$country&term=" + KittyText.encode(query.trim())

    /** Bài đầu tiên có đoạn nghe thử https. */
    fun parse(body: String): Song? {
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return null
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val title = item.optString("trackName").trim()
            val artist = item.optString("artistName").trim()
            val preview = item.optString("previewUrl").trim()
            if (title.isNotEmpty() && artist.isNotEmpty() && preview.startsWith("https://")) return Song(title, artist, preview)
        }
        return null
    }

    /** Gọi mạng (chạy ở luồng nền). */
    fun search(query: String, fetch: (String) -> String? = ::get): Song? {
        val q = query.trim()
        if (q.isEmpty() || q.length > 80) return null
        for (country in listOf("VN", "US")) {
            val body = fetch(url(q, country)) ?: continue
            parse(body)?.let { return it }
        }
        return null
    }

    private fun get(address: String): String? = runCatching {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 6_000
        connection.readTimeout = 10_000
        try {
            if (connection.responseCode != 200) null else connection.inputStream.bufferedReader().use { it.readText() }
        } finally { connection.disconnect() }
    }.getOrNull()
}

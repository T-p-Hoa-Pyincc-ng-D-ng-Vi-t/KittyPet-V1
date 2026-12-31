package com.pyincc.pet.voice

import com.pyincc.pet.learning.KittyMemory
import com.pyincc.pet.petlife.KittyMove
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Lệnh Pet làm trên máy Android (như bản iPhone 0.5.6, chỉ những gì app thường được làm). */
sealed class KittyCommand {
    /** Mở app khác (theo tên gói) hoặc trang web khi máy không có app. */
    data class OpenLink(val name: String, val packageName: String?, val web: String, val category: String? = null) : KittyCommand()
    object OpenSettings : KittyCommand()
    /** Android không cho app thường tắt màn hình: Kitty ngủ, app giảm độ sáng thấp nhất và phủ tối đến khi Sen chạm. */
    object ScreenOff : KittyCommand()
    data class Brightness(val up: Boolean) : KittyCommand()
    data class Torch(val on: Boolean) : KittyCommand()
    data class Timer(val minutes: Int) : KittyCommand()
    /** Đội/đeo/mang hoặc cởi đồ cho mèo. item = [KittyWear.id]; null = cởi hết. */
    data class Wear(val item: String?, val on: Boolean) : KittyCommand()
}

/**
 * Đồ mặc 3D (iPhone PetWear, 24/12/2026 đã bỏ vương miện). Mesh nằm sẵn trong model.glb, mặc định ẩn.
 * 28/12/2026 (như iPhone 0.5.7): bỏ mũ Noel, cả mesh trong GLB; máy đã lưu "santa" thì [decode] tự bỏ qua.
 */
enum class KittyWear(val id: String, val title: String, val isHat: Boolean) {
    PARTY("party", "Nón sinh nhật", true),
    GLASSES("glasses", "Kính râm", false), SHOES("shoes", "Giày bông", false);

    companion object {
        fun of(id: String?) = values().firstOrNull { it.id == id }
        fun decode(raw: String?): Set<KittyWear> = raw.orEmpty().split(',').mapNotNull(::of).toSet()
        fun encode(set: Set<KittyWear>): String = values().filter { it in set }.joinToString(",") { it.id }
        /** Bật/tắt một món; đội mũ mới thì cất mũ cũ. */
        fun toggle(item: KittyWear, raw: String?): String {
            val set = decode(raw).toMutableSet()
            if (item in set) set -= item else { if (item.isHat) set.removeAll { it.isHat }; set += item }
            return encode(set)
        }
        fun apply(raw: String?, command: KittyCommand.Wear): String {
            if (command.item == null) return ""
            val item = of(command.item) ?: return raw.orEmpty()
            val set = decode(raw).toMutableSet()
            if (!command.on) set -= item else { if (item.isHat) set.removeAll { it.isHat }; set += item }
            return encode(set)
        }
    }
}

/**
 * Câu trả lời của bộ não. [needs] khác null khi câu cần mạng: app hỏi Gemini hoặc tìm bài trên iTunes rồi mới trả lời.
 */
data class KittyReply(
    val text: String,
    val move: KittyMove? = null,
    val command: KittyCommand? = null,
    val source: Source,
    val encore: KittyMove? = null,
    val needs: Needs? = null,
) {
    enum class Source(val title: String) { COMMAND("Lệnh"), MEMORY("Kitty nhớ"), LOCAL("Kitty offline"), CLOUD("Gemini"), LOOKUP("Tra cứu"), FALLBACK("Kitty chưa hiểu") }
    sealed class Needs {
        /** "Kitty hát bài …": tìm đoạn nghe thử trên iTunes Search API (miễn phí, không key), Gemini giới thiệu một câu. */
        data class Song(val title: String) : Needs()
        /** "Tra cứu …": hỏi Gemini qua Firebase (có internet, tính vào 50 câu mỗi ngày). */
        data class Lookup(val query: String) : Needs()
    }
}

/**
 * Phần offline của bộ não bản iPhone 0.5.6 (ios/KittyPet/PetBrain.swift), đưa sang Android 26/12/2026 (chủ dự án:
 * "chuyển qua build repo android y như bản iphone"). Đứng trước câu có sẵn của [PetLocalDialogue] trong cùng một đường
 * PyinccCore AI: chiêu Sen dạy → hát/tra cứu → lệnh máy → đồ mặc → trí nhớ → lệnh động tác. Trả null khi câu không phải
 * việc của phần này, để [PetLocalDialogue], plugin và Gemini trả lời như cũ (không thêm engine thứ hai).
 */
class KittyBrain(
    private val memory: KittyMemory? = null,
    private val now: () -> LocalDateTime = { LocalDateTime.now() },
    private val random: java.util.Random = java.util.Random(),
) {
    private val lastPick = mutableMapOf<String, Int>()
    /** Điều chủ vừa dạy, chờ chủ xác nhận ("Kitty nhớ vậy nha?"). Chưa xác nhận thì không lưu. */
    private var pendingTrick: KittyMemory.Trick? = null
    private var pendingGreeting: String? = null
    val waitingForConfirmation: Boolean get() = pendingTrick != null || pendingGreeting != null

    private fun pick(key: String, options: List<String>): String {
        if (options.size <= 1) return options.firstOrNull().orEmpty()
        val previous = lastPick[key]
        val choices = options.indices.filter { it != previous }
        val index = choices[random.nextInt(choices.size)]
        lastPick[key] = index
        return options[index]
    }

    fun respond(text: String, name: String): KittyReply? {
        val reply = answer(text, name) ?: return null
        if (reply.source != KittyReply.Source.COMMAND && (reply.move == null || reply.move == KittyMove.THINK) && reply.needs == null) {
            emotion(KittyText.normalize(text), KittyText.normalize(reply.text))?.let { return reply.copy(move = it) }
        }
        return reply
    }

    private fun answer(text: String, name: String): KittyReply? {
        val n = KittyText.normalize(text)
        if (n.isEmpty()) return null
        confirmTeaching(n, name)?.let { return it }
        teach(text, n, name)?.let { return it }
        useTrick(n, name)?.let { return it }
        sing(text, name)?.let { return it }
        lookup(text, n, name)?.let { return it }
        command(n, text, name)?.let { return it }
        wearCommand(n, name)?.let { return it }
        memory?.let { m ->
            m.recall(n, name)?.let { return KittyReply(it, KittyMove.THINK, source = KittyReply.Source.MEMORY) }
            m.learn(text, n, name)?.let { return KittyReply(it, KittyMove.CLAP, source = KittyReply.Source.MEMORY) }
        }
        return actionCommand(n, name)
    }

    // MARK: Lệnh máy

    private data class AppTarget(val keys: List<String>, val name: String, val pkg: String?, val web: String, val search: String? = null, val category: String? = null)

    private val apps = listOf(
        AppTarget(listOf("youtube", "yu tup", "du tup"), "YouTube", "com.google.android.youtube", "https://m.youtube.com", "https://m.youtube.com/results?search_query="),
        AppTarget(listOf("messenger", "mes"), "Messenger", "com.facebook.orca", "https://www.messenger.com"),
        AppTarget(listOf("facebook", "phay buc", "fb"), "Facebook", "com.facebook.katana", "https://m.facebook.com"),
        AppTarget(listOf("zalo", "da lo"), "Zalo", "com.zing.zalo", "https://zalo.me"),
        AppTarget(listOf("tiktok", "tik tok", "tich toc"), "TikTok", "com.zhiliaoapp.musically", "https://www.tiktok.com", "https://www.tiktok.com/search?q="),
        AppTarget(listOf("instagram", "insta"), "Instagram", "com.instagram.android", "https://www.instagram.com"),
        AppTarget(listOf("ban do", "maps", "map"), "Bản đồ", "com.google.android.apps.maps", "https://maps.google.com", "https://www.google.com/maps/search/?api=1&query="),
        // Bản iPhone mở app Nhạc có sẵn của máy; Android mở app nghe nhạc mặc định của máy.
        AppTarget(listOf("nhac", "music"), "Nhạc", null, "https://music.youtube.com", category = "android.intent.category.APP_MUSIC"),
        AppTarget(listOf("gmail", "mail", "email", "hop thu"), "Mail", null, "https://mail.google.com", category = "android.intent.category.APP_EMAIL"),
        AppTarget(listOf("trinh duyet", "web", "chrome"), "Trình duyệt", null, "https://www.google.com"),
        AppTarget(listOf("google", "gu gou", "gu go"), "Google", null, "https://www.google.com"),
    )

    private fun command(n: String, original: String, name: String): KittyReply? {
        fun has(vararg p: String) = KittyText.has(n, p.toList())
        fun r(text: String, move: KittyMove?, command: KittyCommand? = null) = KittyReply(text, move, command, KittyReply.Source.COMMAND)
        val wantsOpen = has("mo", "bat", "vao", "len", "open")
        if (has("tat man hinh", "khoa man hinh", "tat dien thoai", "tat may", "tat dt", "khoa may", "khoa dien thoai")) {
            return r("Android không cho app tắt màn hình, nên $name đi ngủ và làm tối màn hình nè. Máy sẽ tự khóa như bình thường. Sen chạm là sáng lại.",
                KittyMove.SLEEP, KittyCommand.ScreenOff)
        }
        if (has("thu may", "hom nay thu", "thu gi", "la thu may")) return r("Hôm nay là ${weekday()}, ngày ${date()}.", KittyMove.THINK)
        if (has("may gio", "bay gio la", "xem gio", "gio roi")) return r("Bây giờ là ${time()} nè Sen.", KittyMove.THINK)
        if (has("ngay may", "ngay bao nhieu", "hom nay la ngay", "thang may")) return r("Hôm nay là ${weekday()}, ngày ${date()}.", KittyMove.THINK)
        if (has("den pin", "den flash", "den chieu")) {
            val on = !has("tat")
            return r(if (on) "$name bật đèn pin rồi nè!" else "$name tắt đèn pin rồi.", KittyMove.CLAP, KittyCommand.Torch(on))
        }
        if (has("do sang", "sang len", "toi lai", "toi di", "giam sang", "tang sang")) {
            val up = has("tang", "sang len", "cao") && !has("giam", "toi")
            return r(if (up) "Tăng sáng cho Sen dễ nhìn nè." else "$name giảm sáng cho đỡ chói mắt nha.", KittyMove.STRETCH, KittyCommand.Brightness(up))
        }
        if (has("am luong", "to len", "nho lai", "tat tieng")) {
            return r("$name chưa chỉnh âm lượng giúp Sen được. Sen bấm nút âm lượng bên hông máy nhé.", KittyMove.SORRY)
        }
        if (has("camera", "chup anh", "may anh")) {
            return r("$name chưa mở camera giúp Sen được. Sen mở app Máy ảnh của điện thoại nhé.", KittyMove.SORRY)
        }
        if (has("goi dien", "nhan tin", "goi cho")) {
            return r("$name chưa gọi điện hay nhắn tin thay Sen được. Bản sau tớ sẽ học thêm nha.", KittyMove.SORRY)
        }
        if (has("hen gio", "dat gio", "bam gio")) {
            val minutes = n.split(' ').mapNotNull { it.toIntOrNull() }.firstOrNull() ?: 5
            val m = minutes.coerceIn(1, 120)
            return r("$name hẹn giờ $m phút nha. Sen để app mở, hết giờ tớ gọi Sen.", KittyMove.CLAP, KittyCommand.Timer(m))
        }
        if (has("cai dat", "settings") && wantsOpen) return r("$name mở Cài đặt của app cho Sen nè.", KittyMove.HELLO, KittyCommand.OpenSettings)
        val weather = if (has("thoi tiet")) KittyText.searchQuery(original) ?: "thời tiết hôm nay" else null
        val query = weather ?: KittyText.searchQuery(original)
        if (query != null) {
            val encoded = KittyText.encode(query)
            val target = apps.firstOrNull { it.search != null && KittyText.has(n, it.keys) }
            if (target?.search != null) {
                return r("$name tìm \"$query\" trên ${target.name} cho Sen nè.", KittyMove.THINK,
                    KittyCommand.OpenLink(target.name, null, target.search + encoded))
            }
            return r("$name tìm \"$query\" trên Google cho Sen nè.", KittyMove.THINK,
                KittyCommand.OpenLink("Google", null, "https://www.google.com/search?q=$encoded"))
        }
        if (wantsOpen) {
            apps.firstOrNull { KittyText.has(n, it.keys) }?.let {
                return r("$name mở ${it.name} cho Sen nè!", KittyMove.HELLO, KittyCommand.OpenLink(it.name, it.pkg, it.web, it.category))
            }
            if (has("ung dung", "app")) return r("Sen nói tên app nhé, ví dụ \"mở YouTube\" hay \"mở Zalo\".", KittyMove.THINK)
        }
        return null
    }

    // MARK: Dạy chiêu

    private val yesWords = listOf("dung", "dung roi", "dung vay", "u", "uh", "um", "ok", "oke", "okay", "phai", "phai roi", "co", "nho nhe",
        "nho di", "nho nha", "chuan", "chuan roi", "yes", "duoc", "duoc roi", "dung the")
    private val noWords = listOf("khong", "khong phai", "sai", "sai roi", "thoi", "huy", "no", "khong dung", "dung nho", "khoi")

    private fun confirmTeaching(n: String, name: String): KittyReply? {
        if (pendingTrick == null && pendingGreeting == null) return null
        val trick = pendingTrick
        val greeting = pendingGreeting
        pendingTrick = null
        pendingGreeting = null
        val first = n.split(' ').take(3).joinToString(" ")
        val yes = yesWords.any { n == it || first.startsWith("$it ") || first == it }
        val no = noWords.any { n == it || first.startsWith("$it ") || first == it }
        if (yes == no) return null  // không rõ đồng ý hay không: bỏ điều đang chờ, trả lời câu này như thường
        val m = memory
        if (!yes || m == null) return KittyReply("Vậy $name chưa nhớ. Sen dạy lại tớ nha.", KittyMove.THINK, source = KittyReply.Source.MEMORY)
        if (trick != null) {
            m.saveTrick(trick)
            return KittyReply("$name nhớ rồi! Lần sau Sen nói \"${trick.phrase}\" là tớ làm liền.", KittyMove.CLAP, source = KittyReply.Source.MEMORY)
        }
        if (greeting != null) {
            m.saveGreeting(greeting)
            return KittyReply("$name nhớ rồi! Từ mai mở app là tớ chào: $greeting", KittyMove.HELLO, source = KittyReply.Source.MEMORY)
        }
        return null
    }

    private fun useTrick(n: String, name: String): KittyReply? {
        val m = memory ?: return null
        var said = n
        for (lead in listOf("kitty", KittyText.normalize(name))) if (lead.isNotEmpty() && said.startsWith("$lead ")) said = said.drop(lead.length + 1)
        val found = m.trick(said) ?: m.trick(n) ?: return null
        val (trick, leveledUp) = m.useTrick(found)
        val move = KittyMove.of(trick.action) ?: KittyMove.CLAP
        var text = trick.line ?: pick("trick", listOf("$name làm liền nè!", "Chiêu Sen dạy đây!", "Xem $name nè!"))
        if (leveledUp) text += " Chiêu này $name lên cấp ${trick.level} rồi đó!"
        val encore = if (trick.level >= 3) (if (move == KittyMove.CLAP) KittyMove.DANCE else KittyMove.CLAP) else null
        return KittyReply(text, move, source = KittyReply.Source.MEMORY, encore = encore)
    }

    /** "Khi tớ nói X thì (Kitty) Y", "dạy Kitty chào: Z". Chưa lưu: hỏi lại chủ trước. */
    private fun teach(original: String, n: String, name: String): KittyReply? {
        val words = KittyText.words(original)
        val norms = words.map(KittyText::normalize)
        for (lead in listOf("day kitty chao", "kitty chao to la", "tu nay chao to la", "tu nay kitty chao to la", "day kitty cach chao")) {
            val leadWords = lead.split(' ')
            val start = KittyText.find(leadWords, norms) ?: continue
            val rest = words.drop(start + leadWords.size).toMutableList()
            while (rest.isNotEmpty() && (KittyText.trimPunct(rest.first().lowercase()) in listOf("là", "la", "rằng", "bằng", "câu", "") || rest.first() == ":")) rest.removeAt(0)
            val line = rest.joinToString(" ").trim(' ', ':', '"', '“', '”', '\'')
            if (line.isEmpty() || line.length > 100) return null
            pendingGreeting = line
            return KittyReply("$name nhớ câu chào này nha: $line. Đúng không Sen?", KittyMove.THINK, source = KittyReply.Source.MEMORY)
        }
        val leads = listOf("moi khi to noi", "moi khi toi noi", "moi khi minh noi", "khi to noi", "khi toi noi", "khi minh noi", "khi em noi",
            "neu to noi", "neu toi noi", "neu minh noi", "luc to noi", "luc toi noi")
        for (lead in leads) {
            val leadWords = lead.split(' ')
            val start = KittyText.find(leadWords, norms) ?: continue
            val afterLead = start + leadWords.size
            val thi = (afterLead until norms.size).firstOrNull { norms[it] == "thi" } ?: return null
            if (thi <= afterLead) return null
            val phrase = words.subList(afterLead, thi).joinToString(" ").trim(' ', ',', ':', '"', '“', '”', '\'')
            val trigger = KittyText.normalize(phrase)
            if (trigger.isEmpty() || trigger.split(' ').size > 8) return null
            val doWords = words.drop(thi + 1).toMutableList()
            while (doWords.isNotEmpty() && KittyText.normalize(doWords.first()) in listOf("kitty", KittyText.normalize(name), "hay", "phai", "se", "thi", "ban", "em")) doWords.removeAt(0)
            val doNorm = KittyText.normalize(doWords.joinToString(" "))
            var line: String? = null
            val say = doWords.indexOfFirst { KittyText.normalize(it) == "noi" }
            if (say >= 0) {
                val said = doWords.drop(say + 1).joinToString(" ").trim(' ', ':', '"', '“', '”', '\'')
                if (said.isNotEmpty()) line = said.take(100)
            }
            val move = actionCommand(doNorm, name)?.move ?: if (line == null) null else KittyMove.HELLO
            if (move == null && line == null) {
                return KittyReply("$name chưa hiểu phải làm gì. Sen thử: khi tớ nói $phrase thì Kitty nhảy múa.", KittyMove.THINK, source = KittyReply.Source.MEMORY)
            }
            pendingTrick = KittyMemory.Trick(trigger, phrase, move?.id, line, 0, java.time.LocalDate.now().toEpochDay())
            val what = listOfNotNull(move?.title?.lowercase(), line?.let { "nói \"$it\"" }).joinToString(" và ")
            return KittyReply("$name nhớ vậy nha: khi Sen nói \"$phrase\" thì tớ $what. Đúng không?", KittyMove.THINK, source = KittyReply.Source.MEMORY)
        }
        return null
    }

    // MARK: Hát và tra cứu

    private fun sing(original: String, name: String): KittyReply? {
        val words = KittyText.words(original)
        val norms = words.map(KittyText::normalize)
        val bai = norms.indices.firstOrNull { i -> norms[i] == "bai" && i > 0 && norms[i - 1] in listOf("hat", "mo", "phat", "bat", "nghe", "choi") } ?: return null
        val rest = words.drop(bai + 1).toMutableList()
        if (rest.isNotEmpty() && KittyText.normalize(rest.first()) == "hat") rest.removeAt(0)
        val tail = setOf("di", "nha", "nhe", "voi", "giup", "gium", "ho", "nao", "a", "cho", "to", "nghe", "minh", "sen")
        while (rest.isNotEmpty() && KittyText.normalize(rest.last()) in tail) rest.removeAt(rest.lastIndex)
        val title = rest.joinToString(" ").trim { it.isWhitespace() || !it.isLetterOrDigit() }
        if (title.length < 2) return KittyReply("Sen muốn $name hát bài gì nè? Sen nói \"Kitty hát bài\" rồi tên bài nha.", KittyMove.THINK, source = KittyReply.Source.LOOKUP)
        return KittyReply("$name đi tìm bài \"$title\" nha…", KittyMove.THINK, source = KittyReply.Source.LOOKUP, needs = KittyReply.Needs.Song(title))
    }

    private fun lookup(original: String, n: String, name: String): KittyReply? {
        if (!KittyText.has(n, listOf("tra cuu", "tim hieu ve", "cho to biet ve", "cho minh biet ve"))) return null
        val words = KittyText.words(original)
        val norms = words.map(KittyText::normalize)
        for (lead in listOf(listOf("tra", "cuu"), listOf("tim", "hieu", "ve"), listOf("cho", "to", "biet", "ve"), listOf("cho", "minh", "biet", "ve"))) {
            val start = KittyText.find(lead, norms) ?: continue
            val rest = words.drop(start + lead.size).toMutableList()
            val skip = setOf("giup", "gium", "ho", "cho", "to", "minh", "sen", "ve", "thong", "tin", "xem", "voi")
            while (rest.isNotEmpty() && KittyText.normalize(rest.first()) in skip) rest.removeAt(0)
            val tail = setOf("di", "nha", "nhe", "voi", "gium", "giup", "ho", "nao", "a")
            while (rest.isNotEmpty() && KittyText.normalize(rest.last()) in tail) rest.removeAt(rest.lastIndex)
            val query = rest.joinToString(" ").trim { it.isWhitespace() || !it.isLetterOrDigit() }
            if (query.length < 2) return null
            return KittyReply("$name đi tra cứu \"$query\" nha…", KittyMove.THINK, source = KittyReply.Source.LOOKUP, needs = KittyReply.Needs.Lookup(query))
        }
        return null
    }

    // MARK: Lệnh động tác

    fun actionCommand(n: String, name: String): KittyReply? {
        val map = listOf(
            KittyMove.BALLET to listOf("ba le", "mua ba le"),
            KittyMove.DANCE to listOf("nhay", "mua di", "nhay mua", "lac lu", "quay di", "hat di", "hat bai", "hat cho"),
            KittyMove.ANGRY to listOf("gian", "gian doi", "hon doi", "tuc gian", "noi gian", "gian di", "hu qua", "do hu"),
            KittyMove.CRY to listOf("khoc", "khoc nhe", "ghet", "buon di", "mit uot"),
            KittyMove.CLAP to listOf("vo tay", "hoan ho"),
            KittyMove.LAUGH to listOf("cuoi di", "cuoi len", "cuoi cai", "chuyen cuoi", "ke chuyen", "choc cuoi"),
            KittyMove.EAT to listOf("an di", "an ca", "an com", "doi bung", "cho an", "an gi"),
            KittyMove.SLEEP to listOf("ngu di", "di ngu", "ngu ngon", "chuc ngu ngon"),
            KittyMove.SIT to listOf("ngoi xuong", "ngoi di", "ngoi im"),
            KittyMove.LIE to listOf("nam xuong", "nam ngua", "nam di", "lan ra"),
            KittyMove.WALK to listOf("di dao", "di bo", "di vong"),
            KittyMove.STRETCH to listOf("vuon vai", "tap the duc", "duoi nguoi"),
            KittyMove.THINK to listOf("suy nghi", "nghi di"),
            KittyMove.SORRY to listOf("xin loi"),
            KittyMove.YAWN to listOf("ngap di", "ngap thu"),
            KittyMove.SURPRISED to listOf("ngac nhien"),
            KittyMove.SHY to listOf("mac co", "ngai ngung"),
            KittyMove.EXCITED to listOf("mung ro", "vui len"),
            KittyMove.THANKS to listOf("cam on", "yeu kitty", "thuong kitty", "iu kitty", "yeu em", "thuong em", "iu em", "yeu lam", "thuong lam", "iu lam"),
            KittyMove.HELLO to listOf("chao", "xin chao", "hello", "hi", "alo"),
        )
        fun has(vararg p: String) = KittyText.has(n, p.toList())
        for ((move, keys) in map) {
            if (!KittyText.has(n, keys)) continue
            val text = when {
                move == KittyMove.CRY && has("ghet") -> "Sen ghét $name thật hả… huhu, tớ buồn lắm…"
                move == KittyMove.ANGRY && has("hu qua", "do hu") -> "Hứ! $name không có hư đâu nha!"
                move == KittyMove.LAUGH && has("ke chuyen", "chuyen cuoi", "choc cuoi") -> pick("joke", listOf(
                    "Vì sao mèo không chơi bài? Vì sợ gặp con… chó! Hi hi.",
                    "Hôm qua $name đuổi theo cái đuôi cả buổi, mà nó cứ chạy theo tớ hoài.",
                    "Mèo đi học môn gì giỏi nhất? Môn ngủ trưa đó Sen!"))
                move == KittyMove.DANCE && has("hat di", "hat bai", "hat cho") -> pick("sing", listOf(
                    "Meo meo meo, rửa mặt như mèo… $name vừa hát vừa nhảy nè!", "La la la… $name hát chưa hay, Sen đừng cười nha."))
                move == KittyMove.THANKS && has("thuong", "yeu", "iu") -> pick("love", listOf("$name cũng thương Sen nhất luôn!", "Hì hì, $name yêu Sen nhiều lắm!"))
                move == KittyMove.HELLO -> pick("hello", listOf("$name đây. Sen gọi tớ hả?", "Chào Sen! Hôm nay Sen vui không?"))
                else -> pick(move.id, move.lines(name))
            }
            return KittyReply(text, move, source = KittyReply.Source.COMMAND)
        }
        return null
    }

    // MARK: Đồ cho mèo bằng lời

    private fun wearCommand(n: String, name: String): KittyReply? {
        val items = listOf(
            KittyWear.PARTY to listOf("non sinh nhat", "mu sinh nhat", "non tiec", "mu tiec", "mu chop"),
            KittyWear.GLASSES to listOf("kinh ram", "kinh mat", "mat kinh", "kinh"),
            KittyWear.SHOES to listOf("giay", "dep le", "dep bong", "giay bong"),
        )
        fun has(p: List<String>) = KittyText.has(n, p)
        val off = has(listOf("coi", "thao", "go", "bo ra", "bo mu", "bo kinh", "bo giay", "cat"))
        val on = has(listOf("doi", "deo", "mang", "mac", "thu", "xo")) || (has(listOf("di")) && has(listOf("giay", "dep le", "dep bong", "giay bong")))
        if (off && has(listOf("het do", "het", "tat ca", "do ra")) && items.none { has(it.second) }) {
            return KittyReply("$name cởi hết đồ rồi nè, nhẹ cả người!", KittyMove.STRETCH, KittyCommand.Wear(null, false), KittyReply.Source.COMMAND)
        }
        if (!(on || off)) return null
        val item = items.firstOrNull { has(it.second) }?.first ?: return null
        if (off) return KittyReply("$name cởi ${item.title.lowercase()} ra rồi nè.", KittyMove.STRETCH, KittyCommand.Wear(item.id, false), KittyReply.Source.COMMAND)
        val verb = if (item.isHat) "đội" else if (item == KittyWear.GLASSES) "đeo" else "mang"
        val line = pick("wear", listOf("$name $verb ${item.title.lowercase()} rồi nè, đẹp không Sen?", "Xong! ${item.title} hợp với $name ghê!"))
        return KittyReply(line, KittyMove.SHY, KittyCommand.Wear(item.id, true), KittyReply.Source.COMMAND)
    }

    // MARK: Ngày giờ

    private fun weekday(): String = listOf("thứ Hai", "thứ Ba", "thứ Tư", "thứ Năm", "thứ Sáu", "thứ Bảy", "Chủ nhật")[now().dayOfWeek.value - 1]
    private fun date(): String = now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    private fun time(): String = now().format(DateTimeFormatter.ofPattern("HH:mm"))

    companion object {
        /** Câu hỏi "… là gì / là ai" (không phải chuyện của Sen hay Kitty): tra qua Gemini có internet. null = không phải. */
        fun implicitLookup(original: String, name: String): String? {
            val cleaned = original.trim { it.isWhitespace() || !it.isLetterOrDigit() }
            val words = KittyText.words(cleaned)
            val norms = words.map(KittyText::normalize)
            if (words.size < 3 || norms.takeLast(2) !in listOf(listOf("la", "gi"), listOf("la", "ai"))) return null
            val subject = words.dropLast(2).toMutableList()
            if (subject.isNotEmpty() && KittyText.normalize(subject.first()) in listOf("kitty", KittyText.normalize(name), "sen", "oi")) subject.removeAt(0)
            val joined = subject.joinToString(" ").trim { it.isWhitespace() || !it.isLetterOrDigit() }
            val personal = listOf("to", "minh", "toi", "tao", "ban", "cau", "kitty", "em", "sen")
            if (personal.any { it in KittyText.normalize(joined).split(' ') } || joined.length < 2) return null
            return joined
        }

        fun lookupQuestion(query: String) = "Tra cứu giúp tớ, trả lời đúng sự thật: $query"
        fun songQuestion(title: String, artist: String) = "Giới thiệu thật ngắn, một câu, về bài hát \"$title\" của $artist."

        /** Cảm xúc hợp với câu Sen nói (ưu tiên) hoặc câu Kitty trả lời. null = giữ như cũ. */
        fun emotion(n: String, r: String): KittyMove? {
            fun has(t: String, vararg p: String) = KittyText.has(t, p.toList())
            if (has(n, "do ngoc", "ngoc qua", "ngoc the", "xau xi", "xau qua", "do xau", "do dot", "ngu qua", "do hu", "hu qua", "bo may", "im di", "phien qua")) return KittyMove.ANGRY
            if (has(n, "ghet", "khong thuong", "khong choi voi", "bo kitty", "bo em", "tam biet mai mai")) return KittyMove.CRY
            if (has(n, "buon", "met qua", "met moi", "dang met", "chan qua", "chan ghe", "chan nan", "co don", "that bai", "diem kem", "bi la",
                    "bi om", "dang om", "dau dau", "muon khoc", "stress", "ap luc", "that tinh")) return KittyMove.SORRY
            if (has(n, "yeu kitty", "yeu em", "yeu ban", "yeu lam", "yeu qua", "thuong kitty", "thuong em", "thuong lam", "thuong qua", "nho kitty", "nho em", "om cai")) return KittyMove.THANKS
            if (has(n, "dang yeu", "de thuong", "xinh", "cute", "dep qua", "dep ghe", "dep the")) return KittyMove.SHY
            if (has(n, "gioi qua", "gioi ghe", "gioi lam", "gioi the", "ngoan", "tuyet voi")) return KittyMove.LAUGH
            if (has(n, "wow", "troi oi", "oi troi", "ui troi", "bat ngo", "that a", "that sao", "that khong", "ghe vay", "khong the tin")) return KittyMove.SURPRISED
            if (has(n, "vui qua", "vui ghe", "hanh phuc", "dau roi", "duoc diem", "thang roi", "len luong", "sinh nhat", "chuc mung", "yeah")) return KittyMove.CLAP
            if (has(n, "nghe nhac", "bai nhac", "am nhac", "nhac hay", "bai hat", "hat cho")) return KittyMove.GROOVE
            if (has(r, "haha", "ha ha", "hi hi", "hihi", "vui qua", "buon cuoi")) return KittyMove.LAUGH
            if (has(r, "xin loi", "tiec qua", "buon qua")) return KittyMove.SORRY
            if (has(r, "thuong sen", "yeu sen")) return KittyMove.THANKS
            return null
        }

        /** Câu buồn hay vui của chủ để ghi theo giờ (bản iPhone PetController.mood). */
        fun mood(n: String): String? = when {
            KittyText.has(n, listOf("buon", "met qua", "met moi", "dang met", "chan qua", "chan nan", "co don", "muon khoc", "stress", "ap luc", "that tinh")) -> "sad"
            KittyText.has(n, listOf("vui qua", "vui ghe", "hanh phuc", "tuyet voi", "dau roi", "thang roi")) -> "happy"
            else -> null
        }
    }
}

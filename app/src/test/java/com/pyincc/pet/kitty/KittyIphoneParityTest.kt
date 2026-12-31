package com.pyincc.pet.kitty

import com.pyincc.pet.ai.KittySongSearch
import com.pyincc.pet.learning.KittyMemory
import com.pyincc.pet.petlife.KittyAddress
import com.pyincc.pet.petlife.KittyAwareness
import com.pyincc.pet.petlife.KittyGreeting
import com.pyincc.pet.petlife.KittyMove
import com.pyincc.pet.petlife.KittyShakeCounter
import com.pyincc.pet.petlife.KittyTouchPolicy
import com.pyincc.pet.petlife.PetAnimation
import com.pyincc.pet.render3d.PetAnimationPresentationPolicy
import com.pyincc.pet.render3d.PetBodyPlayback
import com.pyincc.pet.voice.KittyBrain
import com.pyincc.pet.voice.KittyCommand
import com.pyincc.pet.voice.KittyReply
import com.pyincc.pet.voice.KittyText
import com.pyincc.pet.voice.KittyWear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Bản Android có cùng hành vi với bản iPhone 0.5.6 (26/12/2026, chủ dự án: "chuyển qua build repo android y như bản iphone").
 * Các câu thử lấy đúng câu bài thử máy ảo của bản iPhone (.github/workflows/build-ios-sim.yml nhánh ios-demo).
 */
class KittyIphoneParityTest {
    private val pet = "Kitty"
    private fun brain(memory: KittyMemory? = null) = KittyBrain(memory, now = { LocalDateTime.of(2026, 12, 26, 9, 5) }, random = java.util.Random(1))

    @Test fun `normalize folds Vietnamese like the iPhone brain`() {
        assertEquals("kitty tim giup to quan pho gan day nha", KittyText.normalize("Kitty tìm giúp tớ quán phở gần đây nha!"))
        assertEquals("di dao", KittyText.normalize("Đi dạo"))
    }

    @Test fun `device commands answer date, time, search, open, torch, timer and screen off`() {
        val b = brain()
        assertEquals("Hôm nay là thứ Bảy, ngày 26/12/2026.", b.respond("Hôm nay thứ mấy?", pet)!!.text)
        assertTrue(b.respond("mấy giờ rồi", pet)!!.text.contains("09:05"))
        val search = b.respond("Kitty tìm giúp tớ quán phở gần đây nha", pet)!!
        val link = search.command as KittyCommand.OpenLink
        assertEquals("Google", link.name)
        assertEquals("https://www.google.com/search?q=qu%C3%A1n%20ph%E1%BB%9F%20g%E1%BA%A7n%20%C4%91%C3%A2y", link.web)
        val yt = b.respond("mở YouTube tìm nhạc thiếu nhi", pet)!!.command as KittyCommand.OpenLink
        assertEquals("YouTube", yt.name)
        assertTrue(yt.web.startsWith("https://m.youtube.com/results?search_query=nh"))
        val zalo = b.respond("mở Zalo đi", pet)!!.command as KittyCommand.OpenLink
        assertEquals("com.zing.zalo", zalo.packageName)
        assertEquals(KittyCommand.Torch(true), b.respond("bật đèn pin", pet)!!.command)
        assertEquals(KittyCommand.Torch(false), b.respond("tắt đèn pin", pet)!!.command)
        assertEquals(KittyCommand.Timer(10), b.respond("hẹn giờ 10 phút", pet)!!.command)
        assertEquals(KittyCommand.ScreenOff, b.respond("tắt màn hình", pet)!!.command)
        assertEquals(KittyCommand.Brightness(false), b.respond("giảm sáng đi", pet)!!.command)
    }

    @Test fun `move commands and emotions pick the iPhone moves`() {
        val b = brain()
        assertEquals(KittyMove.DANCE, b.respond("Kitty nhảy đi", pet)!!.move)
        assertEquals(KittyMove.CRY, b.respond("khóc nhè đi", pet)!!.move)
        assertEquals(KittyMove.ANGRY, b.respond("giận dỗi đi", pet)!!.move)
        assertEquals(KittyMove.BALLET, b.respond("múa ba lê", pet)!!.move)
        assertEquals(KittyMove.SORRY, KittyBrain.emotion(KittyText.normalize("Hôm nay tớ buồn quá"), ""))
        assertEquals(KittyMove.SHY, KittyBrain.emotion(KittyText.normalize("Kitty dễ thương ghê"), ""))
        assertEquals(KittyMove.SURPRISED, KittyBrain.emotion(KittyText.normalize("wow thật á"), ""))
        assertEquals("sad", KittyBrain.mood(KittyText.normalize("tớ mệt quá")))
    }

    @Test fun `every move maps to a clip the Android renderer can play`() {
        for (move in KittyMove.values()) {
            val clip = PetAnimationPresentationPolicy.forAnimation(move.animation).clip
            assertTrue(move.name, clip.isNotBlank())
        }
        assertEquals("Dance", PetAnimationPresentationPolicy.forAnimation(PetAnimation.DANCING).clip)
        assertEquals("Cry", PetAnimationPresentationPolicy.forAnimation(PetAnimation.CRYING).clip)
        assertEquals("Angry", PetAnimationPresentationPolicy.forAnimation(PetAnimation.SULKING).clip)
        // ANGRY cũ của Android vẫn là vươn vai (RaiseHand), không đổi động tác đang có.
        assertEquals("RaiseHand", PetAnimationPresentationPolicy.forAnimation(PetAnimation.ANGRY).clip)
    }

    @Test fun `two step moves play their first step then hold, and finish after both`() {
        val playback = PetBodyPlayback()
        val start = 1_000_000_000L
        assertEquals("Hello", playback.select(PetAnimation.EXCITED, 1, start).clip)
        val afterIntro = start + 2_900L * 1_000_000L
        assertEquals("Clap", playback.select(PetAnimation.EXCITED, 1, afterIntro).clip)
        assertFalse(playback.isComplete(afterIntro))
        assertTrue(playback.isComplete(start + 6_000L * 1_000_000L))
        assertTrue(PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.EXCITED) > 5_000L)
    }

    @Test fun `wear commands follow the Store rules and the crown stays out`() {
        val b = brain()
        val party = b.respond("Kitty đội nón sinh nhật đi", pet)!!
        assertEquals(KittyCommand.Wear("party", true), party.command)
        var raw = KittyWear.apply("", party.command as KittyCommand.Wear)
        assertEquals("party", raw)
        raw = KittyWear.apply(raw, b.respond("đeo kính râm", pet)!!.command as KittyCommand.Wear)
        assertEquals(setOf(KittyWear.PARTY, KittyWear.GLASSES), KittyWear.decode(raw))
        // 28/12/2026 (như iPhone 0.5.7): mũ Noel đã bỏ; lời nói không ra lệnh đội mũ, đồ đã lưu "santa" tự bỏ qua.
        assertNull(KittyWear.of("santa"))
        assertNull(b.respond("Kitty đội mũ Noel", pet)?.command as? KittyCommand.Wear)
        assertEquals("glasses", KittyWear.encode(KittyWear.decode("santa,glasses")))
        assertEquals("", KittyWear.apply(raw, b.respond("cởi hết đồ", pet)!!.command as KittyCommand.Wear))
        assertNull(KittyWear.of("crown"))
        assertEquals("", KittyWear.encode(KittyWear.decode(null)))   // cài mới: không đeo gì
    }

    @Test fun `a taught trick survives an app restart and levels up`() {
        var saved = ""
        val address = KittyAddress()
        val first = KittyMemory(address, null, save = { saved = it })
        val b = brain(first)
        val ask = b.respond("khi tớ nói bùm chíu thì Kitty nhảy múa", pet)!!
        assertTrue(ask.text, ask.text.contains("Đúng không"))
        assertTrue(b.waitingForConfirmation)
        assertEquals(KittyReply.Source.MEMORY, b.respond("đúng rồi", pet)!!.source)
        // Tắt app mở lại: đọc trí nhớ từ file đã lưu.
        val again = brain(KittyMemory(address, saved))
        val used = again.respond("bùm chíu", pet)!!
        assertEquals(KittyMove.DANCE, used.move)
        assertEquals(KittyReply.Source.MEMORY, used.source)
    }

    @Test fun `a taught greeting is kept and used on the first open of the day`() {
        var saved = ""
        val address = KittyAddress()
        val memory = KittyMemory(address, null, save = { saved = it })
        val b = brain(memory)
        b.respond("dạy Kitty chào: Chào buổi sáng Boss iu", pet)
        b.respond("ok", pet)
        val reopened = KittyMemory(address, saved)
        assertEquals("Chào buổi sáng Boss iu", reopened.greeting)
        val beat = KittyGreeting.learned(reopened, pet)!!
        assertEquals("Chào buổi sáng Boss iu", beat.line)
        assertFalse(beat.address)
    }

    @Test fun `saying no forgets the pending trick`() {
        val memory = KittyMemory(KittyAddress())
        val b = brain(memory)
        b.respond("khi tớ nói xin chào sếp thì Kitty vỗ tay", pet)
        assertEquals("Vậy Kitty chưa nhớ. Sen dạy lại tớ nha.", b.respond("không", pet)!!.text)
        assertTrue(memory.tricks.isEmpty())
    }

    @Test fun `memory keeps the whole liked phrase and filters private numbers`() {
        val memory = KittyMemory(KittyAddress())
        val b = brain(memory)
        b.respond("Tớ thích ăn đồ ngọt nha", pet)
        assertEquals("ăn đồ ngọt", memory.top(KittyMemory.Kind.LIKE))
        assertEquals("Sen thích ăn đồ ngọt nè!", b.respond("tớ thích gì", pet)!!.text)
        assertNull(memory.learn("nhớ giúp tớ mật khẩu là 123456", KittyText.normalize("nhớ giúp tớ mật khẩu là 123456"), pet))
    }

    @Test fun `intro answer sets how Kitty calls the owner and Sen is replaced`() {
        val address = KittyAddress()
        val (beat, left) = KittyGreeting.answer("gọi mình là Boss, nam, 25 tuổi", 2, address, pet)!!
        assertEquals("Boss", address.call)
        assertEquals(KittyAddress.Gender.MALE, address.gender)
        assertEquals(25, address.age)
        assertEquals(0, left)
        assertTrue(beat.line.startsWith("Rất vui được làm quen với Boss! Từ giờ Kitty sẽ gọi là Boss nha"))
        assertEquals("Boss về rồi! Kitty chờ Boss nè.", address.apply("Sen về rồi! Kitty chờ Sen nè."))
        assertEquals("Senna", address.apply("Senna"))
        val girl = KittyAddress.parseIntro("dạ mình là chị Hoa, con gái, năm nay 40 tuổi")
        assertEquals("chị Hoa", girl.call)
        assertEquals(KittyAddress.Gender.FEMALE, girl.gender)
        assertEquals(40, girl.age)
        assertNull(KittyGreeting.answer("Kitty nhảy đi", 2, KittyAddress(), pet))
    }

    @Test fun `song and lookup requests ask for the network step`() {
        val b = brain()
        val song = b.respond("Kitty tìm và hát bài Thiệp Hồng Viết Tên Em", pet)!!
        assertEquals(KittyReply.Needs.Song("Thiệp Hồng Viết Tên Em"), song.needs)
        val look = b.respond("tra cứu giúp tớ mèo Ba Tư", pet)!!
        assertEquals(KittyReply.Needs.Lookup("mèo Ba Tư"), look.needs)
        assertEquals("Sơn Tùng", KittyBrain.implicitLookup("Sơn Tùng là ai?", pet))
        assertNull(KittyBrain.implicitLookup("Kitty là ai?", pet))
    }

    @Test fun `iTunes results give the first song with an https preview`() {
        val body = """{"results":[{"trackName":"A","artistName":"B","previewUrl":"http://x"},
            {"trackName":"Thiệp Hồng Viết Tên Em","artistName":"Ca sĩ","previewUrl":"https://audio.example/p.m4a"}]}"""
        assertEquals(KittySongSearch.Song("Thiệp Hồng Viết Tên Em", "Ca sĩ", "https://audio.example/p.m4a"), KittySongSearch.parse(body))
        var asked = mutableListOf<String>()
        assertNull(KittySongSearch.search("bài lạ") { asked.add(it); """{"results":[]}""" })
        assertEquals(2, asked.size)   // kho Việt Nam rồi kho quốc tế
        assertTrue(asked[0].contains("country=VN"))
    }

    @Test fun `touch reacts by region, sulks at six taps and cries at ten`() {
        val touch = KittyTouchPolicy(java.util.Random(2))
        assertEquals("head", KittyTouchPolicy.region(0.8))
        assertEquals("belly", KittyTouchPolicy.region(0.3))
        assertEquals("feet", KittyTouchPolicy.region(0.1))
        assertEquals(0.62, KittyTouchPolicy.parseHeight("0.62")!!, 0.0)
        assertNull(KittyTouchPolicy.parseHeight(""))
        val head = touch.tap(0, 0.8, false, pet)!!
        assertTrue(head.move == KittyMove.THANKS || head.move == KittyMove.LAUGH)
        for (i in 1..4) touch.tap(i * 100L, null, false, pet)
        assertEquals(KittyMove.ANGRY, touch.tap(500, null, false, pet)!!.move)
        for (i in 6..8) assertNull(touch.tap(i * 100L, null, false, pet))
        assertEquals(KittyMove.CRY, touch.tap(1_000, null, false, pet)!!.move)
        assertEquals(KittyMove.HELLO, KittyTouchPolicy().tap(0, null, true, pet)!!.move)
    }

    @Test fun `awareness welcomes back, notices battery, yawns late and gets bored`() {
        val aware = KittyAwareness(java.util.Random(3))
        val hour = 3_600_000L
        assertEquals(KittyMove.EXCITED, aware.welcomeBack(10 * hour, 5 * hour, false, pet)!!.move)
        assertNull(aware.welcomeBack(10 * hour, 8 * hour, false, pet))
        assertNull(aware.welcomeBack(10 * hour, 5 * hour, true, pet))
        assertEquals(KittyMove.TIRED, aware.check(0, 10, false, 15, false, 0, true, pet)!!.move)
        assertEquals(KittyMove.THANKS, aware.check(1_000, 10, true, 15, false, 1_000, true, pet)!!.move)
        assertEquals(KittyMove.YAWN, aware.check(2_000, 21, true, 80, false, 2_000, true, pet)!!.move)
        assertNull(aware.check(3_000, 21, true, 80, true, 3_000, true, pet))
        assertEquals(KittyMove.BORED, aware.check(300_000, 15, true, 80, true, 0, true, pet)!!.move)
        assertNull(aware.check(400_000, 15, true, 80, true, 0, true, pet))
        assertEquals(KittyMove.DIZZY, aware.shaken(0, pet)!!.move)
        assertNull(aware.shaken(5_000, pet))
        val shake = KittyShakeCounter()
        assertFalse(shake.sample(0, 0.0, 0.0, 1.0))
        assertFalse(shake.sample(100, 3.0, 0.0, 0.0))
        assertFalse(shake.sample(200, 3.0, 0.0, 0.0))
        assertTrue(shake.sample(300, 3.0, 0.0, 0.0))
    }

    @Test fun `bond grows by days played together`() {
        var day = LocalDate.of(2026, 12, 1)
        val memory = KittyMemory(KittyAddress(), today = { day })
        repeat(7) { memory.noteDay(); day = day.plusDays(1) }
        assertEquals(7, memory.daysTogether)
        assertEquals("bạn thân", memory.bondName)
        val beat = KittyGreeting.learned(memory, pet)!!
        assertEquals(KittyMove.EXCITED, beat.move)
    }
}

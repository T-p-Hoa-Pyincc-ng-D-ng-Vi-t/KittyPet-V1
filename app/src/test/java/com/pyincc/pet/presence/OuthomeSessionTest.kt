package com.pyincc.pet.presence

import com.pyincc.pet.petlife.PetAnimation
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Chủ dự án 17/12/2026 (thay mốc 5+5 phút của 08/12): ngoài Home tối đa 15 phút — 10 phút không chạm → ngủ;
 * ngủ 5 phút → về Home; chạm thì tính lại từ đầu. Giờ ngủ 23:00–06:00: chạm thì thức, 5 phút không chạm thì ngủ lại.
 */
class OuthomeSessionTest {
    private val min = 60_000L

    @Test fun sleepsAfterTenMinutesThenGoesHomeAfterFiveMoreAsleep() {
        val s = OuthomeSession()
        s.start(0)
        assertEquals(OuthomeSession.Decision.KEEP, s.tick(9 * min))
        assertEquals(OuthomeSession.Decision.FALL_ASLEEP, s.tick(10 * min))
        assertTrue(s.asleep)
        assertEquals(OuthomeSession.Decision.KEEP, s.tick(14 * min))
        assertEquals(OuthomeSession.Decision.GO_HOME, s.tick(15 * min))
        assertTrue(s.finished)
        assertEquals(OuthomeSession.Decision.KEEP, s.tick(16 * min)) // chỉ về Home một lần
    }

    @Test fun touchWhileAwakeRestartsTheTenMinutes() {
        val s = OuthomeSession()
        s.start(0)
        assertFalse(s.onUserInteraction(4 * min))
        assertEquals(OuthomeSession.Decision.KEEP, s.tick(13 * min))
        assertEquals(OuthomeSession.Decision.FALL_ASLEEP, s.tick(14 * min))
    }

    @Test fun touchWhileAsleepWakesThePetAndTheCycleRepeats() {
        val s = OuthomeSession()
        s.start(0)
        assertEquals(OuthomeSession.Decision.FALL_ASLEEP, s.tick(10 * min))
        assertTrue(s.onUserInteraction(12 * min)) // đánh thức
        assertFalse(s.asleep)
        assertEquals(OuthomeSession.Decision.KEEP, s.tick(21 * min))
        assertEquals(OuthomeSession.Decision.FALL_ASLEEP, s.tick(22 * min))
        assertEquals(OuthomeSession.Decision.GO_HOME, s.tick(27 * min))
    }

    @Test fun nightTouchWakesThePetThenFiveIdleMinutesPutItBackToSleep() {
        val s = OuthomeSession()
        s.start(0)
        assertEquals(OuthomeSession.Decision.KEEP, s.tick(4 * min, night = true))
        assertEquals(OuthomeSession.Decision.FALL_ASLEEP, s.tick(5 * min, night = true))
        assertTrue(s.onUserInteraction(6 * min))
        assertEquals(OuthomeSession.Decision.KEEP, s.tick(10 * min, night = true))
        assertEquals(OuthomeSession.Decision.FALL_ASLEEP, s.tick(11 * min, night = true))
    }

    @Test fun screenOffStopsImmediately() {
        val s = OuthomeSession()
        s.start(0)
        assertEquals(OuthomeSession.Decision.OFF_NOW, s.onScreenOff())
        assertTrue(s.finished)
    }

    @Test fun fourEntranceGroupsOfThreeRealActionsNeverRepeatTheLastGroup() {
        assertEquals(4, OuthomeSession.ENTRANCE_GROUPS.size)
        val allowed = setOf(PetAnimation.CLAPPING, PetAnimation.ANGRY, PetAnimation.PLAYFUL, PetAnimation.HAPPY, PetAnimation.THINKING)
        OuthomeSession.ENTRANCE_GROUPS.forEach { g ->
            assertEquals(3, g.size)
            assertTrue(g.all { it in allowed })
            assertEquals(3, g.toSet().size)
        }
        assertTrue(OuthomeSession.ENTRANCE_GROUPS.any { it.containsAll(listOf(PetAnimation.CLAPPING, PetAnimation.ANGRY, PetAnimation.PLAYFUL)) })
        val s = OuthomeSession(random = Random(5))
        var last: Int? = null
        val seen = mutableSetOf<Int>()
        repeat(100) {
            val g = s.entranceGroup(last)
            assertNotEquals(last, g)
            seen += g
            last = g
        }
        assertEquals(setOf(0, 1, 2, 3), seen)
    }

    @Test fun entranceStepsLastAtLeastTheMeasuredClip() {
        assertTrue(OuthomeSession.stepMs(PetAnimation.CLAPPING) >= 3_000L)
        assertTrue(OuthomeSession.stepMs(PetAnimation.ANGRY) >= 2_400L)
        assertTrue(OuthomeSession.stepMs(PetAnimation.PLAYFUL) >= 2_800L)
        assertTrue(OuthomeSession.stepMs(PetAnimation.HAPPY) >= 2_200L)
    }

    @Test fun posesNeverRepeatBackToBack() {
        val s = OuthomeSession(random = Random(7))
        var last = s.nextPose()
        repeat(200) {
            val next = s.nextPose()
            assertNotEquals(last, next)
            assertTrue(next in OuthomeSession.POSES)
            last = next
        }
    }

    @Test fun spotsStayInsideSafeArea() {
        val r = Random(3)
        repeat(500) {
            val p = OuthomePlacement.randomSafeSpot(1080, 2340, 600, topInset = 120, bottomInset = 260, margin = 24, random = r)
            assertTrue(p.x in 24..(1080 - 600 - 24))
            assertTrue(p.y in 144..(2340 - 260 - 600 - 24))
            val q = OuthomePlacement.stepFrom(p, 1080, 2340, 600, 120, 260, 24, maxStep = 150, random = r)
            assertTrue(q.x in 24..(1080 - 600 - 24))
            assertTrue(q.y in 144..(2340 - 260 - 600 - 24))
        }
    }

    @Test fun outsidePetStartsBottomRightThenWhereUserLeftIt() {
        val first = OuthomePlacement.startSpot(null, 1080, 2340, 600, 120, 260, 24)
        assertEquals(OuthomePlacement.Spot(1080 - 600 - 24, 2340 - 260 - 600 - 24), first)
        val saved = OuthomePlacement.startSpot(OuthomePlacement.Spot(100, 144), 1080, 2340, 600, 120, 260, 24)
        assertEquals(OuthomePlacement.Spot(100, 144), saved)
        // Màn hình đổi kích thước: chỗ cũ bị kéo về trong vùng an toàn.
        val off = OuthomePlacement.startSpot(OuthomePlacement.Spot(5_000, -50), 1080, 2340, 600, 120, 260, 24)
        assertEquals(OuthomePlacement.Spot(1080 - 600 - 24, 144), off)
    }

    @Test fun droppedPetSnapsToNearestTopOrBottomEdge() {
        val top = OuthomePlacement.snapToEdge(OuthomePlacement.Spot(300, 500), 1080, 2340, 600, 120, 260, 24)
        assertEquals(OuthomePlacement.Spot(300, 144), top)
        val bottom = OuthomePlacement.snapToEdge(OuthomePlacement.Spot(-20, 1200), 1080, 2340, 600, 120, 260, 24)
        assertEquals(OuthomePlacement.Spot(24, 2340 - 260 - 600 - 24), bottom)
    }

    @Test fun tallerPetWindowStaysAboveBottomEdge() {
        // 14/12/2026: khung cao 630, ngang 600. Mép dưới tính theo chiều cao, không theo bề ngang.
        val first = OuthomePlacement.startSpot(null, 1080, 2340, 600, 120, 260, 24, petHeight = 630)
        assertEquals(OuthomePlacement.Spot(1080 - 600 - 24, 2340 - 260 - 630 - 24), first)
        val bottom = OuthomePlacement.snapToEdge(OuthomePlacement.Spot(300, 1500), 1080, 2340, 600, 120, 260, 24, petHeight = 630)
        assertEquals(2340 - 260 - 630 - 24, bottom.y)
        assertEquals(630, com.pyincc.pet.ui.PetOverlaySizing.heightPx(600))
    }

    @Test fun walkingStaysOnTheSameRow() {
        val r = Random(9)
        val from = OuthomePlacement.Spot(200, 144)
        repeat(50) { assertEquals(144, OuthomePlacement.stepFrom(from, 1080, 2340, 600, 120, 260, 24, 150, r).y) }
    }

    @Test fun outsideEntranceLineUsesPetName() {
        repeat(10) { assertTrue(OuthomeLines.entrance("Miu", Random(it.toLong())).contains("Miu")) }
        assertTrue(OuthomeLines.entrance("  ", Random(1)).contains("Kitty béo"))
    }

    /** Chủ dự án 20/12/2026: sau nhóm lúc ra ngoài, Pet tự chọn ngẫu nhiên — đi lang thang hoặc động tác lẻ. */
    @Test fun afterTheEntranceGroupThePetWandersAndActsAtRandom() {
        val s = OuthomeSession(random = Random(7))
        val moves = List(200) { s.nextMove() }
        val walks = moves.count { it is OuthomeMove.Walk }
        assertTrue("đi lang thang đủ thường: $walks/200", walks in 40..90)
        moves.zipWithNext().forEach { (a, b) -> assertFalse(a is OuthomeMove.Walk && b is OuthomeMove.Walk) }
        val poses = moves.filterIsInstance<OuthomeMove.Pose>().map { it.animation }.toSet()
        assertTrue("nhiều động tác khác nhau: $poses", poses.size >= 6)
    }

    @Test fun wanderingStepsAreLongEnoughToSeeAndTurnBackAtTheEdge() {
        val r = Random(3)
        val mid = OuthomePlacement.Spot(400, 1600)
        repeat(100) {
            val q = OuthomePlacement.stepFrom(mid, 1080, 2340, 300, 120, 260, 24, maxStep = 300, random = r, minStep = 100)
            assertTrue(kotlin.math.abs(q.x - mid.x) >= 100 || q.x == 24 || q.x == 1080 - 300 - 24)
            assertEquals(mid.y, q.y)
        }
        // Máy ảo 320 px (Pet rộng 240 px): chỉ còn 56 px để đi, Pet vẫn phải dời chỗ (run 50564049849: from=68 to=68).
        val narrow = OuthomePlacement.Spot(68, 400)
        repeat(50) {
            val q = OuthomePlacement.stepFrom(narrow, 320, 640, 240, 12, 12, 12, maxStep = 240, random = r, minStep = 80)
            assertEquals(12, q.x)
        }
        val edge = OuthomePlacement.Spot(1080 - 300 - 24, 1600)
        repeat(50) {
            val q = OuthomePlacement.stepFrom(edge, 1080, 2340, 300, 120, 260, 24, maxStep = 300, random = r, minStep = 100)
            assertTrue("sát mép phải thì đi vào trong: ${q.x}", q.x <= edge.x - 100)
        }
    }

    /** 31/12/2026: nhịp tự nhiên. Ngồi/nằm nghỉ thì nghỉ lâu, động tác vui thì nghỉ ngắn; nghỉ xen giữa các động tác. */
    @Test fun restingPosesHoldLongerThanActiveMoves() {
        val s = OuthomeSession(random = Random(11))
        repeat(100) {
            val rest = s.pauseAfter(OuthomeMove.Pose(PetAnimation.SITTING))
            val active = s.pauseAfter(OuthomeMove.Pose(PetAnimation.DANCING))
            val walk = s.pauseAfter(OuthomeMove.Walk)
            assertTrue(rest in 14_000L until 24_000L)
            assertTrue(active in 5_000L until 9_000L)
            assertTrue(walk in 5_000L until 9_000L)
        }
        val poses = List(400) { s.nextPose() }
        val rests = poses.count { it in OuthomeSession.REST_POSES }
        assertTrue("nghỉ xen giữa động tác: $rests/400", rests in 120..260)
        poses.windowed(4).forEach { w -> assertEquals("không lặp trong 4 lượt", 4, w.toSet().size) }
    }
}

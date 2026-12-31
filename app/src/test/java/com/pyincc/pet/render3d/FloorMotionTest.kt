package com.pyincc.pet.render3d
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test
class FloorMotionTest {
 @Test fun walksWithoutLeavingFloor() {
  val m=FloorMotion(Random(7)); var travelled=0f
  repeat(10000) { val x=m.x; val z=m.z; m.update(1f/30f,true)
   travelled += kotlin.math.abs(m.x-x)+kotlin.math.abs(m.z-z)
   assertTrue("Pet left the room floor on X: ${m.x}", m.x in HomeSceneLayout.FLOOR_MIN_X..HomeSceneLayout.FLOOR_MAX_X)
   assertTrue("Pet left the room floor on Z: ${m.z}", m.z in HomeSceneLayout.FLOOR_MIN_Z..HomeSceneLayout.FLOOR_MAX_Z)
  }; assertTrue(travelled>1f)
 }
 @Test fun touchAndSleepStopMovement() {
  val m=FloorMotion(Random(7)); repeat(20){m.update(.03f,true)}
  assertTrue(m.moving); m.pause(); val x=m.x;val z=m.z
  repeat(20){m.update(.03f,true)};assertEquals(x,m.x,0f);assertEquals(z,m.z,0f)
  repeat(200){m.update(.03f,false)}; assertFalse(m.moving);assertEquals(x,m.x,0f)
 }
 @Test fun normalLowFpsDoesNotSlowThePet() {
  val fast=FloorMotion(Random(7)); val slow=FloorMotion(Random(7))
  repeat(12){fast.update(1f/30f,true)}
  repeat(4){slow.update(.1f,true)}
  assertEquals(fast.x,slow.x,.0001f);assertEquals(fast.z,slow.z,.0001f)
 }
 @Test fun stalledFrameCannotTeleport() {
  val m=FloorMotion(Random(8));m.update(30f,true)
  assertTrue(kotlin.math.hypot(m.x,m.z)<=.023f)
  assertTrue(m.moving)
 }
 @Test fun firstJourneyHasVisibleTravelInsteadOfTinyShuffling() {
  val m=FloorMotion(Random(7)); repeat(45){m.update(1f/30f,true)}
  assertTrue(kotlin.math.hypot(m.x,m.z)>=.21f)
 }
}

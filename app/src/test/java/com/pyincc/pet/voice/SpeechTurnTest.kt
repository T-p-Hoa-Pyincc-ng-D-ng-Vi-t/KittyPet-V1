package com.pyincc.pet.voice
import org.junit.Assert.*
import org.junit.Test
class SpeechTurnTest {
    @org.junit.Test fun activeSpeechStateEndsOnCancelAndIgnoresLateCompletion() {
        val turn = SpeechTurn()
        org.junit.Assert.assertFalse(turn.isActive())
        val id = turn.begin()
        org.junit.Assert.assertTrue(turn.isActive())
        turn.cancel()
        org.junit.Assert.assertFalse(turn.isActive())
        org.junit.Assert.assertFalse(turn.complete(id))
    }

 @Test fun cancelledCallbackCannotCompleteNewSpeech() {
  val turn = SpeechTurn(); val old = turn.begin(); turn.cancel(); val next = turn.begin()
  assertFalse(turn.complete(old)); assertTrue(turn.complete(next))
 }
 @Test fun completionIsDeliveredOnce() {
  val turn = SpeechTurn(); val id = turn.begin()
  assertTrue(turn.complete(id)); assertFalse(turn.complete(id))
 }
 @Test fun cancelledSpeechCannotComplete() {
  val turn = SpeechTurn(); val id = turn.begin(); turn.cancel()
  assertFalse(turn.complete(id)); assertFalse(turn.complete(null))
 }
}

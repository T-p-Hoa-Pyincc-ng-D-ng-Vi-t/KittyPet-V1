package com.pyincc.pet.ai

import com.pyincc.pet.core.*
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class PetCoreAiOrchestratorTest {
    @Test fun microphoneTakesOverSpeechAndLateSpeechCompletionKeepsCapture() {
        val core = PetCoreAiOrchestrator()
        assertEquals(true, core.tryStart(PetCoreAiOrchestrator.Task.PET_SPEECH))
        assertEquals(true, core.tryStart(PetCoreAiOrchestrator.Task.VOICE_CAPTURE))
        core.finish(PetCoreAiOrchestrator.Task.PET_SPEECH)
        assertEquals(PetCoreAiOrchestrator.Task.VOICE_CAPTURE, core.activeTask())
        assertEquals(false, core.tryStart(PetCoreAiOrchestrator.Task.PET_SPEECH))
        core.finish(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
        assertEquals(true, core.tryStart(PetCoreAiOrchestrator.Task.PET_SPEECH))
    }
    @Test fun touchActionPreservesListeningOwnership() {
        val core = PetCoreAiOrchestrator()
        core.tryStart(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
        val next = core.dispatch(PetCoreAiOrchestrator.Request(
            PetCoreAiOrchestrator.Source.TOUCH, action = com.pyincc.pet.petlife.PetAction.PET))
        assertEquals(PetCoreAiOrchestrator.Route.LOCAL_ACTION, next.route)
        assertEquals(PetCoreAiOrchestrator.Task.VOICE_CAPTURE, core.activeTask())
        assertEquals(false, core.tryStart(PetCoreAiOrchestrator.Task.PET_SPEECH))
    }
    @Test fun touchActionDoesNotReleaseSpeechBeforeItsCompletion() {
        val core = PetCoreAiOrchestrator()
        core.tryStart(PetCoreAiOrchestrator.Task.PET_SPEECH)
        core.dispatch(PetCoreAiOrchestrator.Request(
            PetCoreAiOrchestrator.Source.TOUCH, action = com.pyincc.pet.petlife.PetAction.PLAY))
        assertEquals(PetCoreAiOrchestrator.Task.PET_SPEECH, core.activeTask())
    }
    private fun entitlement(expiry: Instant? = null) = CapabilityEntitlement(
        CapabilityId("pet.ai.advanced"), PackageId("provider"), true,
        AiCapabilityState.FULL_CAPABILITY, expiresAt = expiry,
    )
    @Test fun firstAuthorizedCloudRequestIsNotSuppressedByTimestampOverflow() {
        val core = PetCoreAiOrchestrator()
        assertEquals(PetCoreAiOrchestrator.Route.CLOUD_AI, core.dispatch(
            PetCoreAiOrchestrator.Request(PetCoreAiOrchestrator.Source.TEXT, text="complex request", explicitCloudRequest=true, nowMs=1000L), entitlement()).route)
    }
    @Test fun expiredEntitlementCannotAuthorizeCloud() {
        assertEquals(PetCoreAiOrchestrator.Route.UNAVAILABLE, PetCoreAiOrchestrator().dispatch(
            PetCoreAiOrchestrator.Request(PetCoreAiOrchestrator.Source.TEXT, text="complex request", explicitCloudRequest=true, nowMs=1000L), entitlement(Instant.ofEpochMilli(999L))).route)
    }
    // 23/12/2026: Gemini miễn phí chỉ khi câu có sẵn không trả lời được và Gemini sẵn sàng; tắt thì giữ như cũ.
    @Test fun freeCloudOnlyWhenReadyAndLocalHasNoAnswer() {
        val off = PetCoreAiOrchestrator()
        assertEquals(PetCoreAiOrchestrator.Route.UNAVAILABLE, off.dispatch(
            PetCoreAiOrchestrator.Request(PetCoreAiOrchestrator.Source.VOICE, text = "zxq lượng tử hoa văn", nowMs = 1000L)).route)
        val on = PetCoreAiOrchestrator(freeCloudReady = { true })
        val first = on.dispatch(PetCoreAiOrchestrator.Request(PetCoreAiOrchestrator.Source.VOICE, text = "zxq lượng tử hoa văn", nowMs = 1000L))
        assertEquals(PetCoreAiOrchestrator.Route.CLOUD_AI, first.route)
        assertEquals(PetCoreAiOrchestrator.FREE_CLOUD_REASON, first.reason)
        on.finish(PetCoreAiOrchestrator.Task.CLOUD_AI)
        assertEquals(PetCoreAiOrchestrator.Route.SUPPRESSED, on.dispatch(
            PetCoreAiOrchestrator.Request(PetCoreAiOrchestrator.Source.VOICE, text = "qzx lượng tử thứ hai", nowMs = 2000L)).route)
        assertEquals(PetCoreAiOrchestrator.Route.CLOUD_AI, on.dispatch(
            PetCoreAiOrchestrator.Request(PetCoreAiOrchestrator.Source.VOICE, text = "qzx lượng tử thứ hai", nowMs = 5000L)).route)
    }
}

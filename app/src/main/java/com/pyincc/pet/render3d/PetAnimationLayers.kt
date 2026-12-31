package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.MouthSpeechState

internal data class PetAnimationLayers(val body: PetAnimationPresentation, val mouth: MouthSpeechState)

/** Body clips exclude Jaw tracks. The jaw layer owns speech, chewing and rest. */
internal object PetAnimationLayerPolicy {
    val mouth = PetAnimationPresentation("MouthTalk", speed = 1.08f, loop = true)
    fun layers(body: PetAnimationPresentation, speaking: Boolean) = PetAnimationLayers(
        body, if (speaking) MouthSpeechState.SPEAKING else MouthSpeechState.SILENT,
    )
    /** Pet đang nói khi đứng nghỉ: thân dùng clip Talk thay vì đứng im (miệng vẫn do lớp hàm điều khiển). */
    val talkBody = PetAnimationPresentation("Talk", speed = 1f, loop = true)
    fun body(rendered: PetAnimationPresentation, mouth: MouthSpeechState): PetAnimationPresentation =
        if (mouth == MouthSpeechState.SPEAKING && rendered.clip == "Idle") talkBody else rendered

    fun jaw(layers: PetAnimationLayers): PetAnimationPresentation =
        if (layers.mouth == MouthSpeechState.SPEAKING) mouth else when (layers.body.clip) {
            "Eat" -> layers.body.copy(clip = "EatJaw")
            "Laugh" -> layers.body.copy(clip = "LaughJaw")
            else -> PetAnimationPresentation("JawRest")
        }
}

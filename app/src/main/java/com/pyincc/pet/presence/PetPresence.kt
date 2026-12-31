package com.pyincc.pet.presence

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PetPresence {
    HOME,
    OUTSIDE,
}

data class PetPresenceState(
    val mode: PetPresence = PetPresence.HOME,
) {
    val outsideHome: Boolean get() = mode == PetPresence.OUTSIDE
}

/** Owns only the Pet's Home/outside presence; Voice state is independent. */
class PetPresenceController(initial: PetPresenceState = PetPresenceState()) {
    private var state = initial

    fun snapshot(): PetPresenceState = state

    fun turnOn(): PetPresenceState {
        state = state.copy(mode = PetPresence.OUTSIDE)
        return state
    }

    fun turnOff(): PetPresenceState {
        state = state.copy(mode = PetPresence.HOME)
        return state
    }
}

enum class PetPresenceLaunch {
    START_REQUESTED,
    PERMISSION_REQUIRED,
}

fun petPresenceLaunch(canDrawOverlays: Boolean): PetPresenceLaunch =
    if (canDrawOverlays) PetPresenceLaunch.START_REQUESTED else PetPresenceLaunch.PERMISSION_REQUIRED

enum class PetPresenceServiceStatus { STOPPED, STARTING, VISIBLE, FAILED }

data class PetPresenceServiceState(
    val status: PetPresenceServiceStatus = PetPresenceServiceStatus.STOPPED,
    val failure: String? = null,
)

data class PetPresenceRuntimeState(
    val presence: PetPresence = PetPresence.HOME,
    val pendingOutside: Boolean = false,
)

data class PetPresenceRequest(
    val state: PetPresenceRuntimeState,
    val launch: PetPresenceLaunch,
)

/** The persisted OUTSIDE state is granted only after WindowManager confirms addView. */
object PetPresenceRuntime {
    private val mutableServiceState = MutableStateFlow(PetPresenceServiceState())
    val serviceState: StateFlow<PetPresenceServiceState> = mutableServiceState.asStateFlow()

    fun starting() {
        mutableServiceState.value = PetPresenceServiceState(PetPresenceServiceStatus.STARTING)
    }

    fun visible() {
        mutableServiceState.value = PetPresenceServiceState(PetPresenceServiceStatus.VISIBLE)
    }

    fun failed(reason: String) {
        mutableServiceState.value = PetPresenceServiceState(PetPresenceServiceStatus.FAILED, reason)
    }

    fun stopped() {
        mutableServiceState.value = PetPresenceServiceState(PetPresenceServiceStatus.STOPPED)
    }

    fun requestOutside(canDrawOverlays: Boolean): PetPresenceRequest = PetPresenceRequest(
        state = PetPresenceRuntimeState(PetPresence.HOME, pendingOutside = true),
        launch = petPresenceLaunch(canDrawOverlays),
    )

    fun retryLaunch(state: PetPresenceRuntimeState, canDrawOverlays: Boolean): PetPresenceLaunch? =
        if (state.pendingOutside) petPresenceLaunch(canDrawOverlays) else null

    fun overlayVisibility(state: PetPresenceRuntimeState, visible: Boolean): PetPresenceRuntimeState =
        if (visible) {
            PetPresenceRuntimeState(PetPresence.OUTSIDE, pendingOutside = false)
        } else {
            PetPresenceRuntimeState(PetPresence.HOME, pendingOutside = false)
        }
}

package com.nova.assistant.core

import kotlinx.coroutines.flow.MutableStateFlow

/** Single source of truth for the face state, status line, mic level and mic indicator. */
object RobotStateManager {
    val face = MutableStateFlow(FaceState.SLEEP)
    val status = MutableStateFlow("")
    val level = MutableStateFlow(0f)
    val micOn = MutableStateFlow(false)

    fun set(f: FaceState, text: String? = null) {
        face.value = f
        if (text != null) status.value = text
    }
}

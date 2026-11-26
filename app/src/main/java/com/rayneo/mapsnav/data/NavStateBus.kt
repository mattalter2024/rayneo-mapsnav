package com.rayneo.mapsnav.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object NavStateBus {

    private val _state = MutableStateFlow(NavLiveState())
    val state: StateFlow<NavLiveState> = _state.asStateFlow()

    fun setListenerConnected(connected: Boolean) {
        _state.update { it.copy(listenerConnected = connected) }
    }

    fun setPaused(paused: Boolean) {
        _state.update { it.copy(isPaused = paused) }
    }

    fun togglePaused(): Boolean {
        var nowPaused = false
        _state.update {
            nowPaused = !it.isPaused
            it.copy(isPaused = nowPaused)
        }
        return nowPaused
    }

    fun setDemoRunning(running: Boolean) {
        _state.update { it.copy(isDemoRunning = running) }
    }

    fun recordInstruction(instruction: NavInstruction) {
        _state.update { current ->
            val previousTop = current.recentHistory.firstOrNull()
            val updatedHistory = if (previousTop != null &&
                previousTop.stepKey() == instruction.stepKey() &&
                previousTop.distanceText == instruction.distanceText
            ) {
                current.recentHistory
            } else {
                (listOf(instruction) + current.recentHistory).take(12)
            }
            current.copy(
                currentInstruction = instruction,
                recentHistory = updatedHistory
            )
        }
    }

    fun recordPush(frame: NavHudFrame, reason: String, timestampMs: Long = System.currentTimeMillis()) {
        _state.update { current ->
            current.copy(
                lastPushedFrame = frame,
                lastPushReason = reason,
                lastPushTimeMs = timestampMs,
                pushCount = current.pushCount + 1
            )
        }
    }

    fun recordRawCapture(entry: RawCaptureEntry) {
        _state.update { current ->
            current.copy(
                rawCaptures = (listOf(entry) + current.rawCaptures).take(15)
            )
        }
    }

    fun clearActiveNavigation() {
        _state.update {
            it.copy(
                currentInstruction = null,
                isDemoRunning = false
            )
        }
    }

    fun clearDebugLog() {
        _state.update { it.copy(rawCaptures = emptyList()) }
    }
}

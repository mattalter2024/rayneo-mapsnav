package com.rayneo.mapsnav.glasses

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rayneo.mapsnav.data.NavStateBus
import com.rayneo.mapsnav.data.SettingsRepository

class HudActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PUSH_NOW = "com.rayneo.mapsnav.ACTION_PUSH_NOW"
        const val ACTION_TOGGLE_PAUSE = "com.rayneo.mapsnav.ACTION_TOGGLE_PAUSE"
        const val ACTION_CLEAR_HUD = "com.rayneo.mapsnav.ACTION_CLEAR_HUD"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val settings = SettingsRepository.getOrLoad(context)
        when (intent.action) {
            ACTION_PUSH_NOW -> {
                val current = NavStateBus.state.value.currentInstruction ?: return
                val frame = RayNeoNavBridge.pushToGlasses(context, current, settings)
                if (frame != null) {
                    NavStateBus.recordPush(frame, "Manual re-push")
                }
            }

            ACTION_TOGGLE_PAUSE -> {
                val nowPaused = NavStateBus.togglePaused()
                val current = NavStateBus.state.value.currentInstruction
                if (!nowPaused && current != null) {
                    val frame = RayNeoNavBridge.pushToGlasses(context, current, settings)
                    if (frame != null) {
                        NavStateBus.recordPush(frame, "Resumed HUD")
                    }
                } else if (nowPaused) {
                    RayNeoNavBridge.clearHud(context)
                }
            }

            ACTION_CLEAR_HUD -> {
                NavPushPolicy.reset()
                RayNeoNavBridge.clearHud(context)
            }
        }
    }
}

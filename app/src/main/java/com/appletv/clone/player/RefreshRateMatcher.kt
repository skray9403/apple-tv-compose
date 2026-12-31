package com.appletv.clone.player

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Pure-Kotlin display refresh-rate selector for video playback
 * ported from skray9403/nextplayer (120 Hz cadence lock).
 */
object RefreshRateMatcher {
    const val RELATIVE_TOLERANCE = 0.002

    data class ModeOption(
        val modeId: Int,
        val physicalWidth: Int,
        val physicalHeight: Int,
        val refreshRate: Float,
    )

    fun isCadenceMatch(refreshRate: Float, videoFps: Float): Boolean {
        if (!refreshRate.isFinite() || !videoFps.isFinite() || refreshRate <= 0f || videoFps <= 0f) {
            return false
        }
        if (refreshRate < videoFps * (1.0 - RELATIVE_TOLERANCE)) return false
        val ratio = refreshRate.toDouble() / videoFps.toDouble()
        val k = max(1L, ratio.roundToLong())
        val relErr = abs(ratio - k.toDouble()) / k.toDouble()
        return relErr <= RELATIVE_TOLERANCE
    }

    fun relativeCadenceError(refreshRate: Float, videoFps: Float): Double {
        if (!refreshRate.isFinite() || !videoFps.isFinite() || refreshRate <= 0f || videoFps <= 0f) {
            return Double.POSITIVE_INFINITY
        }
        val ratio = refreshRate.toDouble() / videoFps.toDouble()
        val k = max(1L, ratio.roundToLong())
        return abs(ratio - k.toDouble()) / k.toDouble()
    }

    fun selectBestMode(
        videoFps: Float,
        activeMode: ModeOption?,
        supportedModes: List<ModeOption>?,
    ): ModeOption? {
        if (activeMode == null) return null
        if (!videoFps.isFinite() || videoFps <= 0f || supportedModes.isNullOrEmpty()) return activeMode

        val sameResModes = ArrayList<ModeOption>()
        var modeTop: ModeOption = activeMode

        for (mode in supportedModes) {
            if (!mode.refreshRate.isFinite() || mode.refreshRate <= 0f) continue
            if (mode.physicalWidth == activeMode.physicalWidth &&
                mode.physicalHeight == activeMode.physicalHeight
            ) {
                sameResModes.add(mode)
                if (mode.refreshRate > modeTop.refreshRate) modeTop = mode
            }
        }
        if (sameResModes.size <= 1) return activeMode

        var bestMatch: ModeOption? = null
        var bestErr = Double.POSITIVE_INFINITY
        for (mode in sameResModes) {
            if (isCadenceMatch(mode.refreshRate, videoFps)) {
                val err = relativeCadenceError(mode.refreshRate, videoFps)
                val currentBest = bestMatch
                if (currentBest == null ||
                    mode.refreshRate < currentBest.refreshRate - 0.05f ||
                    (abs(mode.refreshRate - currentBest.refreshRate) <= 0.05f && err < bestErr)
                ) {
                    bestMatch = mode
                    bestErr = err
                }
            }
        }
        return bestMatch ?: modeTop
    }
}

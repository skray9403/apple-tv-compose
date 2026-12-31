package com.appletv.clone.player

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin HDR headroom & perceptual brightness controller
 * ported from skray9403/nextplayer (Pixel 8a verified).
 */
class HdrHeadroomController(
    panelMinNits: Float = DEFAULT_PANEL_MIN_NITS,
    panelNbmMaxNits: Float = DEFAULT_PANEL_NBM_MAX_NITS,
    panelNbmTransition: Float = DEFAULT_PANEL_NBM_TRANSITION,
    panelHbmMaxNits: Float = DEFAULT_PANEL_HBM_MAX_NITS,
    targetHdrSdrRatio: Float = DEFAULT_TARGET_HDR_SDR_RATIO,
    readabilityFloorNits: Float = DEFAULT_READABILITY_FLOOR_NITS,
) {
    private val panelMinNits: Float = panelMinNits.coerceAtLeast(0.1f)
    private val panelNbmMaxNits: Float = panelNbmMaxNits.coerceAtLeast(this.panelMinNits + 1.0f)
    private val panelNbmTransition: Float = panelNbmTransition.coerceIn(0.05f, 0.95f)
    private val panelHbmMaxNits: Float = panelHbmMaxNits.coerceAtLeast(this.panelNbmMaxNits)
    private val targetHdrSdrRatio: Float = targetHdrSdrRatio.coerceAtLeast(1.0f)
    private val readabilityFloorNits: Float = readabilityFloorNits.coerceIn(this.panelMinNits, this.panelHbmMaxNits)

    fun getEffectiveMaxSdrNits(): Float {
        val unclippedCeiling = panelHbmMaxNits / targetHdrSdrRatio
        return unclippedCeiling
            .coerceAtMost(panelHbmMaxNits)
            .coerceAtLeast(readabilityFloorNits)
    }

    fun sliderFractionToScreenBrightness(
        sliderFraction: Float,
        hdrHeadroomLockEnabled: Boolean = true,
    ): Float {
        val clamped = sliderFraction.coerceIn(0f, 1f)
        if (!hdrHeadroomLockEnabled) return clamped
        val sweetSpotNits = getEffectiveMaxSdrNits()
        val targetNits = if (clamped <= HDR_SWEET_SPOT_FRACTION) {
            val u = (clamped / HDR_SWEET_SPOT_FRACTION).coerceIn(0f, 1f)
            val perceptual = u.toDouble().pow(PERCEPTUAL_GAMMA)
            (readabilityFloorNits + perceptual * (sweetSpotNits - readabilityFloorNits)).toFloat()
        } else {
            val v = ((clamped - HDR_SWEET_SPOT_FRACTION) / (1f - HDR_SWEET_SPOT_FRACTION)).coerceIn(0f, 1f)
            val boost = v.toDouble().pow(PERCEPTUAL_GAMMA)
            (sweetSpotNits + boost * (panelHbmMaxNits - sweetSpotNits)).toFloat()
        }
        return nitsToBrightness(targetNits).coerceIn(0f, 1f)
    }

    fun sliderPercentToScreenBrightness(percentage: Int): Float {
        val clamped = percentage.coerceIn(0, 100)
        val fraction = if (clamped == HDR_SWEET_SPOT_PERCENTAGE) HDR_SWEET_SPOT_FRACTION else clamped / 100f
        return sliderFractionToScreenBrightness(fraction, hdrHeadroomLockEnabled = true)
    }

    fun nitsToBrightness(nits: Float): Float {
        val n = nits.coerceIn(panelMinNits, panelHbmMaxNits)
        return if (n <= panelNbmMaxNits) {
            val t = (n - panelMinNits) / (panelNbmMaxNits - panelMinNits)
            (t * panelNbmTransition).coerceIn(0f, 1f)
        } else {
            val t = (n - panelNbmMaxNits) / (panelHbmMaxNits - panelNbmMaxNits)
            (panelNbmTransition + t * (1f - panelNbmTransition)).coerceIn(0f, 1f)
        }
    }

    companion object {
        const val MAX_STEPS = 30
        const val HDR_SWEET_SPOT_STEP = 20
        const val HDR_SWEET_SPOT_FRACTION = HDR_SWEET_SPOT_STEP / MAX_STEPS.toFloat()
        const val HDR_SWEET_SPOT_PERCENTAGE = 67

        const val DEFAULT_PANEL_MIN_NITS = 2.0f
        const val DEFAULT_PANEL_NBM_MAX_NITS = 800.0f
        const val DEFAULT_PANEL_NBM_TRANSITION = 0.57f
        const val DEFAULT_PANEL_HBM_MAX_NITS = 1400.0f
        const val DEFAULT_TARGET_HDR_SDR_RATIO = 8.0f
        const val DEFAULT_READABILITY_FLOOR_NITS = 70.0f
        const val PERCEPTUAL_GAMMA = 2.2

        const val HDR_DIMMED_SUBTITLE_RGB = 0x00B8B8B8
        const val DIALOGUE_BOOST_FLOOR_MB = 450
        const val MAX_ENHANCER_GAIN_MB = 2000

        fun dimHdrSubtitleColor(argb: Int): Int =
            (argb and 0xFF000000.toInt()) or HDR_DIMMED_SUBTITLE_RGB

        fun computeEffectiveEnhancerGainMb(
            userVolumeGainMb: Int,
            dialogueBoostEnabled: Boolean,
        ): Int {
            val baseGain = userVolumeGainMb.coerceAtLeast(0)
            val dialogueFloor = if (dialogueBoostEnabled) DIALOGUE_BOOST_FLOOR_MB else 0
            return (baseGain + dialogueFloor).coerceAtMost(MAX_ENHANCER_GAIN_MB)
        }
    }
}

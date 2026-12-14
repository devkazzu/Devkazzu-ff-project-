package dev.kazzu.godpanel.core

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure sensitivity / DPI mathematics for the DPI Calculator module.
 *
 * All functions are side-effect free so they can be verified with unit tests.
 * The CS-style model is used as the default: `yaw` is the degrees-per-count
 * of one sensitivity unit (0.022 for Counter-Strike titles).
 */
object DpiCalculator {

    /** Default degrees per mouse count at sensitivity 1.0 (CS-style titles). */
    const val DEFAULT_YAW = 0.022

    /** Effective DPI = raw DPI x in-game sensitivity. */
    fun eDpi(dpi: Int, sensitivity: Double): Double = dpi * sensitivity

    /**
     * Centimeters of physical mouse travel required for a full 360° turn.
     *
     * countsFor360 = 360 / (yaw * sensitivity)
     * inches        = countsFor360 / dpi
     * cm            = inches * 2.54
     */
    fun cmPer360(dpi: Int, sensitivity: Double, yaw: Double = DEFAULT_YAW): Double {
        require(dpi > 0) { "dpi must be > 0" }
        require(sensitivity > 0) { "sensitivity must be > 0" }
        require(yaw > 0) { "yaw must be > 0" }
        val counts = 360.0 / (yaw * sensitivity)
        return counts / dpi * 2.54
    }

    /** Inverse of [cmPer360]: sensitivity that yields the requested travel. */
    fun sensitivityFromCm360(
        cm: Double,
        dpi: Int,
        yaw: Double = DEFAULT_YAW
    ): Double {
        require(cm > 0) { "cm must be > 0" }
        require(dpi > 0) { "dpi must be > 0" }
        require(yaw > 0) { "yaw must be > 0" }
        return 360.0 * 2.54 / (cm * dpi * yaw)
    }

    /** Degrees of turn produced by moving [cm] centimeters. */
    fun degreesFor(cm: Double, dpi: Int, sensitivity: Double, yaw: Double = DEFAULT_YAW): Double {
        require(cm >= 0) { "cm must be >= 0" }
        val counts = cm / 2.54 * dpi
        return counts * yaw * sensitivity
    }

    /**
     * Android display density: physical DPI from panel resolution and
     * diagonal size in inches.
     */
    fun physicalDpi(widthPx: Int, heightPx: Int, diagonalInches: Double): Double {
        require(widthPx > 0 && heightPx > 0) { "resolution must be positive" }
        require(diagonalInches > 0) { "diagonal must be > 0" }
        val diagonalPx = sqrt((widthPx * widthPx + heightPx * heightPx).toDouble())
        return diagonalPx / diagonalInches
    }

    /** Logical density DPI implied by a dp value rendered in [px] pixels. */
    fun densityDpi(px: Int, dp: Int): Double {
        require(dp > 0) { "dp must be > 0" }
        return px.toDouble() / dp * 160.0
    }

    /** dp to px conversion for the current density (160 dpi baseline). */
    fun dpToPx(dp: Float, densityDpi: Int): Float =
        dp * densityDpi / 160f

    /** Percent change from [from] to [to], rounded to one decimal. */
    fun percentChange(from: Double, to: Double): Double {
        require(from != 0.0) { "from must not be zero" }
        return ((to - from) / from * 1000.0).roundToInt() / 10.0
    }

    /** Nearest standard mouse DPI step (100 … 25 600). */
    fun nearestStandardDpi(raw: Int): Int {
        val steps = intArrayOf(
            100, 200, 400, 800, 1000, 1200, 1600, 2000, 3200, 4000, 4800,
            6400, 8000, 10000, 12000, 16000, 20000, 25600
        )
        return steps.minByOrNull { kotlin.math.abs(it - raw) } ?: raw
    }

    /** Sensitivity rounded to a friendly 3-decimal display value. */
    fun roundSensitivity(value: Double): Double = floor(value * 1000.0) / 1000.0

    /** 360° yaw expressed in radians (helper for the aim trainer overlay). */
    fun yawRadians(yaw: Double): Double = yaw * PI / 180.0
}

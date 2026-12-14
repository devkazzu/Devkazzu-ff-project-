package dev.kazzu.godpanel.core

/**
 * Configuration of the custom crosshair preview / overlay.
 * Values are clamped on construction so the overlay can never draw an
 * invalid or out-of-range shape.
 */
data class CrosshairConfig(
    val style: Style = Style.CROSS,
    /** Length of each arm in dp. */
    val armLength: Float = 10f,
    /** Gap between the centre and the arms in dp. */
    val gap: Float = 4f,
    /** Stroke thickness in dp. */
    val thickness: Float = 2f,
    /** Draw a centre dot. */
    val dot: Boolean = true,
    /** Draw a contrasting outline around the shape. */
    val outline: Boolean = true,
    /** ARGB colour of the crosshair. */
    val color: Int = 0xFF00E676.toInt(),
    /** Opacity 0..100 applied on top of the colour alpha. */
    val opacity: Int = 100,
    /** Horizontal offset from the centre in dp. */
    val offsetX: Float = 0f,
    /** Vertical offset from the centre in dp. */
    val offsetY: Float = 0f
) {
    enum class Style { CROSS, CIRCLE, DOT, T_SHAPE }

    init {
        require(armLength in MIN_ARM..MAX_ARM) { "armLength out of range" }
        require(gap in 0f..MAX_GAP) { "gap out of range" }
        require(thickness in MIN_THICKNESS..MAX_THICKNESS) { "thickness out of range" }
        require(opacity in 0..100) { "opacity must be 0..100" }
        require(offsetX in -MAX_OFFSET..MAX_OFFSET) { "offsetX out of range" }
        require(offsetY in -MAX_OFFSET..MAX_OFFSET) { "offsetY out of range" }
    }

    /** Colour with the opacity multiplier applied to the alpha channel. */
    fun resolvedColor(): Int {
        val alpha = ((color ushr 24) and 0xFF) * opacity / 100
        return (alpha shl 24) or (color and 0x00FFFFFF)
    }

    /** Returns a copy with every field forced back into the valid range. */
    fun clamped(): CrosshairConfig = CrosshairConfig(
        style = style,
        armLength = armLength.coerceIn(MIN_ARM, MAX_ARM),
        gap = gap.coerceIn(0f, MAX_GAP),
        thickness = thickness.coerceIn(MIN_THICKNESS, MAX_THICKNESS),
        dot = dot,
        outline = outline,
        color = color,
        opacity = opacity.coerceIn(0, 100),
        offsetX = offsetX.coerceIn(-MAX_OFFSET, MAX_OFFSET),
        offsetY = offsetY.coerceIn(-MAX_OFFSET, MAX_OFFSET)
    )

    companion object {
        const val MIN_ARM = 2f
        const val MAX_ARM = 40f
        const val MAX_GAP = 30f
        const val MIN_THICKNESS = 1f
        const val MAX_THICKNESS = 12f
        const val MAX_OFFSET = 60f

        /** Ready-made presets shown in the crosshair module. */
        fun presets(): List<Pair<String, CrosshairConfig>> = listOf(
            "Neon Dot" to CrosshairConfig(
                style = Style.DOT, armLength = 2f, gap = 0f, thickness = 3f,
                dot = true, outline = true, color = 0xFF00E676.toInt()
            ),
            "Crimson Cross" to CrosshairConfig(
                style = Style.CROSS, armLength = 12f, gap = 5f, thickness = 2f,
                dot = false, outline = true, color = 0xFFFF2740.toInt()
            ),
            "Arctic Circle" to CrosshairConfig(
                style = Style.CIRCLE, armLength = 9f, gap = 0f, thickness = 2f,
                dot = false, outline = true, color = 0xFF4DA3FF.toInt()
            ),
            "Pro T-Shape" to CrosshairConfig(
                style = Style.T_SHAPE, armLength = 10f, gap = 4f, thickness = 2f,
                dot = false, outline = false, color = 0xFFFFFFFF.toInt()
            ),
            "Toxic Halo" to CrosshairConfig(
                style = Style.CROSS, armLength = 16f, gap = 8f, thickness = 1f,
                dot = true, outline = false, color = 0xFFB7FF00.toInt(), opacity = 90
            )
        )
    }
}

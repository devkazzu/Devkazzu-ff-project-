package dev.kazzu.godpanel.ui.views

import android.content.Context
import android.graphics.Canvas
import android.view.View
import dev.kazzu.godpanel.core.CrosshairConfig

/** Preview surface that renders a [CrosshairConfig] via [CrosshairRenderer]. */
class CrosshairView(context: Context) : View(context) {

    var config: CrosshairConfig = CrosshairConfig()
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        CrosshairRenderer.draw(
            canvas,
            width / 2f,
            height / 2f,
            resources.displayMetrics.density,
            config
        )
    }
}

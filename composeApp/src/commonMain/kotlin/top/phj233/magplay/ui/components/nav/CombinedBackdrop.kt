package top.phj233.magplay.ui.components.nav

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 组合背景与前景两层 Backdrop，供浮起的玻璃透镜胶囊同时折射页面内容与导航栏图标。
 */
@Stable
internal class CombinedBackdrop(
    private val background: Backdrop,
    private val foreground: Backdrop,
) : Backdrop {
    override val isCoordinatesDependent: Boolean =
        background.isCoordinatesDependent || foreground.isCoordinatesDependent

    override val backdropCoordinates: LayoutCoordinates?
        get() = foreground.backdropCoordinates ?: background.backdropCoordinates

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        with(background) {
            drawBackdrop(density, coordinates, layerBlock, downscaleFactor)
        }
        with(foreground) {
            drawBackdrop(density, coordinates, layerBlock, downscaleFactor)
        }
    }
}

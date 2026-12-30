package com.appletv.clone.ui.motion

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.appletv.clone.data.AppRoute

/**
 * Mirrors Apple TV v3.2.0 `Lafb;` zoom state machine decoded from `classes.dex`.
 */
enum class ZoomTransitionState {
    Closed,
    Opening,
    Open,
    Dragging,
    Returning,
    Closing
}

/**
 * Captures the originating poster/card geometry and palette in root window coordinates
 * so `ZoomTransition` can morph directly from the tapped card's exact `Rect` and corner radius.
 */
@Immutable
data class ZoomCardOrigin(
    val boundsInRoot: Rect,
    val cornerRadius: Dp = 12.dp,
    val artPrimary: Color = Color(0xFF1C1C1E),
    val artSecondary: Color = Color(0xFF0A0A0C),
    val artHighlight: Color = Color(0xFF3A3A3C)
)

@Stable
class ZoomBoundsRegistry {
    private val origins = mutableStateMapOf<String, ZoomCardOrigin>()
    var activeZoomKey by mutableStateOf<String?>(null)
    var transitionState by mutableStateOf(ZoomTransitionState.Closed)

    fun register(key: String, origin: ZoomCardOrigin) {
        if (origin.boundsInRoot.width > 1f && origin.boundsInRoot.height > 1f) {
            origins[key] = origin
        }
    }

    fun getOrigin(key: String?): ZoomCardOrigin? = key?.let { origins[it] }

    fun isSourceHidden(key: String): Boolean {
        return activeZoomKey == key && transitionState != ZoomTransitionState.Closed
    }
}

val LocalZoomBoundsRegistry = compositionLocalOf { ZoomBoundsRegistry() }

fun AppRoute.zoomKey(): String? = when (this) {
    is AppRoute.ShowDetail -> "show:${title.id}"
    is AppRoute.EpisodeDetail -> "ep:${episode.id}"
    is AppRoute.MlsMatchDetail -> "mls:${match.id}"
    is AppRoute.SearchCategory -> "cat:$categoryTitle"
    else -> null
}

fun AppRoute.isZoomRoute(): Boolean = zoomKey() != null

/**
 * Registers a card's root bounds in [LocalZoomBoundsRegistry] and hides it in the draw phase
 * while its matching [ZoomCardOrigin] overlay is actively morphing.
 */
fun Modifier.zoomSourceCard(
    key: String,
    cornerRadius: Dp = 12.dp,
    artPrimary: Color = Color(0xFF1C1C1E),
    artSecondary: Color = Color(0xFF0A0A0C),
    artHighlight: Color = Color(0xFF3A3A3C)
): Modifier = composed {
    val registry = LocalZoomBoundsRegistry.current
    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                val rect = coords.boundsInRoot()
                if (rect.width > 1f && rect.height > 1f) {
                    registry.register(
                        key = key,
                        origin = ZoomCardOrigin(
                            boundsInRoot = rect,
                            cornerRadius = cornerRadius,
                            artPrimary = artPrimary,
                            artSecondary = artSecondary,
                            artHighlight = artHighlight
                        )
                    )
                }
            }
        }
        .graphicsLayer {
            // Read snapshot state in draw/layer phase only -> zero recomposition across poster shelves
            alpha = if (registry.isSourceHidden(key)) 0f else 1f
        }
}

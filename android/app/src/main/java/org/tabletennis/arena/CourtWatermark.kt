package org.tabletennis.arena

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

private const val WatermarkOpacity = 0.085f
private val LocalWatermarkBounds = staticCompositionLocalOf<State<Rect?>?> { null }

@Composable
internal fun WithCourtWatermark(content: @Composable () -> Unit) {
    val bounds = remember { mutableStateOf<Rect?>(null) }
    CompositionLocalProvider(LocalWatermarkBounds provides bounds) {
        Box(Modifier.fillMaxSize()) {
            content()
            BoxWithConstraints(
                Modifier.fillMaxSize().safeDrawingPadding().padding(bottom = 94.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_court_watermark),
                    contentDescription = null,
                    modifier = Modifier
                        .size(minOf(maxWidth * 0.67f, maxHeight * 0.56f, 300.dp))
                        .onGloballyPositioned { coordinates ->
                            val origin = coordinates.positionOnScreen()
                            bounds.value = if (origin.isSpecified) Rect(origin, coordinates.size.toSize()) else null
                        },
                    alpha = WatermarkOpacity
                )
            }
        }
    }
}

@Composable
internal fun ArenaAlertDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    val bounds = LocalWatermarkBounds.current
    val painter = painterResource(R.drawable.ic_court_watermark)
    val shape = AlertDialogDefaults.shape
    var dialogOrigin by remember { mutableStateOf(Offset.Unspecified) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        shape = shape,
        modifier = Modifier
            .onGloballyPositioned { dialogOrigin = it.positionOnScreen() }
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                val dialogClip = Path().apply { addOutline(outline) }
                onDrawWithContent {
                    drawContent()
                    val watermark = bounds?.value ?: return@onDrawWithContent
                    if (!dialogOrigin.isSpecified) return@onDrawWithContent
                    val offset = watermark.topLeft - dialogOrigin
                    clipPath(dialogClip) {
                        translate(offset.x, offset.y) {
                            with(painter) { draw(watermark.size, alpha = WatermarkOpacity) }
                        }
                    }
                }
            }
    )
}

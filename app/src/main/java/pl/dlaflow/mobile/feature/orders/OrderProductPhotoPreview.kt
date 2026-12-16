package pl.dlaflow.mobile.feature.orders

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowHeaderIconButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnailLoader

private const val PreviewMaxDimension = 1_024
private const val MaxZoom = 4f

@Composable
internal fun OrderProductPhotoPreview(
    colors: DlaFlowComposeColors,
    item: OrderItem,
    loader: DlaFlowThumbnailLoader,
    onDismiss: () -> Unit,
) {
    var photo by remember(item.image, loader) { mutableStateOf<ImageBitmap?>(null) }
    var loadFinished by remember(item.image, loader) { mutableStateOf(false) }
    LaunchedEffect(item.image, loader) {
        val originalUrl = item.image.removeSuffix("?variant=thumb").removeSuffix("?variant=thumbnail")
        photo = loader.loadPreview(originalUrl)
            ?: item.image.takeIf { it != originalUrl }?.let { loader.loadPreview(it) }
        loadFinished = true
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
                .background(colors.appBg)
                .safeDrawingPadding()
                .testTag("orders_detail_photo_preview"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.orders_product_photo_preview),
                    modifier = Modifier.weight(1f),
                    color = colors.textStrong,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                DlaFlowHeaderIconButton(
                    colors = colors,
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.orders_product_photo_close),
                    outlined = true,
                    onClick = onDismiss,
                )
            }
            val bitmap = photo
            if (bitmap != null) {
                ZoomableOrderProductPhoto(
                    colors = colors,
                    bitmap = bitmap,
                    description = stringResource(R.string.orders_label_product_image, item.name),
                    modifier = Modifier.weight(1f),
                )
            } else {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (loadFinished) {
                        Text(stringResource(R.string.orders_product_photo_failed), color = colors.textStrong)
                    } else {
                        val loadingLabel = stringResource(R.string.orders_product_photo_loading)
                        CircularProgressIndicator(
                            modifier = Modifier.semantics { contentDescription = loadingLabel },
                            color = colors.primary,
                        )
                    }
                }
            }
        }
    }
}

private suspend fun DlaFlowThumbnailLoader.loadPreview(url: String): ImageBitmap? =
    runCatching { load(url, PreviewMaxDimension) }
        .onFailure { if (it is CancellationException) throw it }
        .getOrNull()

@Composable
private fun ZoomableOrderProductPhoto(
    colors: DlaFlowComposeColors,
    bitmap: ImageBitmap,
    description: String,
    modifier: Modifier,
) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(bitmap, viewport) { mutableFloatStateOf(1f) }
    var offset by remember(bitmap, viewport) { mutableStateOf(Offset.Zero) }
    val viewportSize = Size(viewport.width.toFloat(), viewport.height.toFloat())
    val photoSize = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
    val fit = ContentScale.Fit.computeScaleFactor(photoSize, viewportSize)
    val center = Offset(viewportSize.width / 2f, viewportSize.height / 2f)

    fun transform(focus: Offset, pan: Offset, targetZoom: Float) {
        val newZoom = targetZoom.coerceIn(1f, MaxZoom)
        val newOffset = offset + pan + (focus - center - offset) * (1f - newZoom / zoom)
        val maxX = ((photoSize.width * fit.scaleX * newZoom - viewportSize.width) / 2f).coerceAtLeast(0f)
        val maxY = ((photoSize.height * fit.scaleY * newZoom - viewportSize.height) / 2f).coerceAtLeast(0f)
        offset = Offset(newOffset.x.coerceIn(-maxX, maxX), newOffset.y.coerceIn(-maxY, maxY))
        zoom = newZoom
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .onSizeChanged { viewport = it }
                .clipToBounds()
                .pointerInput(bitmap, viewport) {
                    detectTransformGestures { centroid, pan, scale, _ ->
                        transform(centroid, pan, zoom * scale)
                    }
                }
                .pointerInput(bitmap, viewport) {
                    detectTapGestures(onDoubleTap = { point ->
                        transform(point, Offset.Zero, if (zoom > 1f) 1f else 2f)
                    })
                },
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = offset.x
                    translationY = offset.y
                },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            DlaFlowHeaderIconButton(
                colors = colors,
                icon = Icons.Rounded.ZoomOut,
                contentDescription = stringResource(R.string.orders_product_photo_zoom_out),
                enabled = zoom > 1f,
                outlined = true,
                onClick = { transform(center, Offset.Zero, zoom / 2f) },
            )
            DlaFlowHeaderIconButton(
                colors = colors,
                icon = Icons.Rounded.ZoomIn,
                contentDescription = stringResource(R.string.orders_product_photo_zoom_in),
                enabled = zoom < MaxZoom,
                outlined = true,
                onClick = { transform(center, Offset.Zero, zoom * 2f) },
            )
        }
    }
}

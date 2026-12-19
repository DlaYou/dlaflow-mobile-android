package pl.dlaflow.mobile.feature.orders

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowHeaderIconButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton

private const val MaxRenderedPageDimension = 1_600

@Composable
internal fun OrderDocumentPreview(
    colors: DlaFlowComposeColors,
    orderNumber: String,
    document: OrderDocument,
    loader: OrderDocumentLoader,
    onDismiss: () -> Unit,
) {
    val cacheDir = LocalContext.current.cacheDir
    var retry by remember { mutableIntStateOf(0) }
    var pageNumber by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(orderNumber, document.id, loader, retry) {
        failed = false
        bitmap = null
        pageCount = 0
        try {
            withContext(Dispatchers.IO) {
                val pdf = loader.load(orderNumber, document.id) ?: throw IOException()
                openOrderPdf(cacheDir, pdf).use { renderer ->
                    val count = renderer.pageCount
                    if (count == 0) throw IOException()
                    withContext(Dispatchers.Main) { pageCount = count }
                    snapshotFlow { pageNumber }.collect { index ->
                        withContext(Dispatchers.Main) { bitmap = null }
                        val image = renderer.openPage(index).use { renderOrderPdfPage(it) }
                        withContext(Dispatchers.Main) {
                            if (index == pageNumber) bitmap = image
                        }
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
            pageCount = 0
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOn),
    ) {
        Column(
            Modifier.fillMaxSize().background(colors.appBg).safeDrawingPadding().testTag("orders_document_preview"),
        ) {
            val title = orderDocumentTitle(document)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, color = colors.textStrong, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (document.number.isNotBlank()) Text(document.number, color = colors.textMuted, fontSize = 13.sp)
                }
                DlaFlowHeaderIconButton(
                    colors = colors,
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.orders_related_close),
                    onClick = onDismiss,
                )
            }
            val image = bitmap
            if (image != null) {
                ZoomableOrderPreview(colors, image, title, Modifier.weight(1f))
            } else {
                Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    if (failed) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(R.string.orders_document_pdf_failed), color = colors.textStrong)
                            DlaFlowSecondaryButton(
                                colors = colors,
                                icon = Icons.Rounded.Refresh,
                                text = stringResource(R.string.orders_retry),
                                onClick = { retry++ },
                            )
                        }
                    } else {
                        val loading = stringResource(R.string.orders_document_pdf_loading)
                        CircularProgressIndicator(
                            modifier = Modifier.semantics { contentDescription = loading },
                            color = colors.primary,
                        )
                    }
                }
            }
            if (pageCount > 1) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DlaFlowHeaderIconButton(
                        colors = colors,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.orders_document_pdf_previous),
                        enabled = pageNumber > 0,
                        onClick = { pageNumber-- },
                    )
                    Text(stringResource(R.string.orders_document_pdf_page, pageNumber + 1, pageCount), color = colors.textStrong)
                    DlaFlowHeaderIconButton(
                        colors = colors,
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.orders_document_pdf_next),
                        enabled = pageNumber + 1 < pageCount,
                        onClick = { pageNumber++ },
                    )
                }
            }
        }
    }
}

private fun openOrderPdf(cacheDir: File, pdf: ByteArray): PdfRenderer {
    val file = File.createTempFile("order-preview-", ".pdf", cacheDir)
    try {
        file.writeBytes(pdf)
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            return PdfRenderer(descriptor)
        } catch (error: Exception) {
            descriptor.close()
            throw error
        }
    } finally {
        file.delete()
    }
}

private fun renderOrderPdfPage(page: PdfRenderer.Page): ImageBitmap {
    val scale = MaxRenderedPageDimension.toFloat() / maxOf(page.width, page.height)
    val bitmap = Bitmap.createBitmap(
        (page.width * scale).toInt().coerceAtLeast(1),
        (page.height * scale).toInt().coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    bitmap.eraseColor(Color.WHITE)
    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
    return bitmap.asImageBitmap()
}

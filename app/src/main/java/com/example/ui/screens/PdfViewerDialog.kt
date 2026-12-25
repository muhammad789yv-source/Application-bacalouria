package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.utils.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PdfViewerDialog(
    uri: Uri,
    title: String,
    initialPage: Int = 0,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val appSettings by remember { AppPreferences.get(context).state }.collectAsStateWithLifecycle()

    DisposableEffect(view, appSettings.keepScreenOnWhileReading) {
        val prev = view.keepScreenOn
        view.keepScreenOn = appSettings.keepScreenOnWhileReading
        onDispose { view.keepScreenOn = prev }
    }
    var pageCount by remember(uri) { mutableIntStateOf(0) }
    var currentPage by remember(uri) { mutableIntStateOf(initialPage.coerceAtLeast(0)) }
    var renderedBitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(uri) { mutableStateOf(true) }
    var errorMessage by remember(uri) { mutableStateOf<String?>(null) }

    val rendererHolder = remember(uri) {
        var fd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var openError: String? = null
        try {
            fd = context.contentResolver.openFileDescriptor(uri, "r")
            if (fd != null) {
                renderer = PdfRenderer(fd)
            } else {
                openError = "تعذر فتح ملف PDF المحدد."
            }
        } catch (e: Exception) {
            openError = "الملف غير صالح أو يحتاج إلى إعادة اختياره."
            runCatching { fd?.close() }
            fd = null
        }
        Triple(fd, renderer, openError)
    }

    DisposableEffect(rendererHolder) {
        val (fd, renderer, openErr) = rendererHolder
        if (openErr != null) {
            errorMessage = openErr
            isLoading = false
        } else if (renderer != null) {
            pageCount = renderer.pageCount
            currentPage = currentPage.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { fd?.close() }
        }
    }

    LaunchedEffect(rendererHolder, currentPage) {
        val renderer = rendererHolder.second ?: return@LaunchedEffect
        if (renderer.pageCount <= 0) {
            errorMessage = "الملف لا يحتوي على صفحات قابلة للعرض."
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        val targetIndex = currentPage.coerceIn(0, renderer.pageCount - 1)
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                synchronized(renderer) {
                    renderer.openPage(targetIndex).use { page ->
                        val scale = (1440f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.6f)
                        val width = (page.width * scale).toInt().coerceIn(300, 1800)
                        val height = (page.height * scale).toInt().coerceIn(400, 2600)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }.getOrNull()
        }
        if (bitmap != null) {
            renderedBitmap = bitmap
            errorMessage = null
        } else {
            errorMessage = "تعذر عرض هذه الصفحة من الملف."
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (pageCount > 0) {
                                Text(
                                    text = "صفحة ${currentPage + 1} من $pageCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pdf_viewer_close_button"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "إغلاق عارض PDF")
                        }
                    }
                }

                // Page Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        errorMessage != null -> {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        renderedBitmap != null -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 6.dp,
                                color = Color.White,
                            ) {
                                Image(
                                    bitmap = renderedBitmap!!.asImageBitmap(),
                                    contentDescription = "صفحة ${currentPage + 1} من $title",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    if (isLoading && errorMessage == null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            shadowElevation = 4.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("جاري عرض الصفحة...", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Footer page navigation
                if (pageCount > 1) {
                    HorizontalDivider()
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Slider(
                                value = currentPage.toFloat(),
                                onValueChange = { currentPage = it.toInt().coerceIn(0, pageCount - 1) },
                                valueRange = 0f..(pageCount - 1).toFloat(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledTonalIconButton(
                                    onClick = { if (currentPage > 0) currentPage -= 1 },
                                    enabled = currentPage > 0,
                                    modifier = Modifier.testTag("pdf_prev_page_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "الصفحة السابقة")
                                }
                                Text(
                                    text = "${currentPage + 1} / $pageCount",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                FilledTonalIconButton(
                                    onClick = { if (currentPage < pageCount - 1) currentPage += 1 },
                                    enabled = currentPage < pageCount - 1,
                                    modifier = Modifier.testTag("pdf_next_page_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "الصفحة التالية")
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp).width(1.dp))
            }
        }
    }
}

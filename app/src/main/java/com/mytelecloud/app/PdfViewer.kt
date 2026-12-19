package com.mytelecloud.app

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NavigateBefore
import androidx.compose.material.icons.filled.NavigateNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun PdfViewerOverlay(uri: Uri, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var pageCount by remember(uri) { mutableStateOf(0) }
    var currentPage by remember(uri) { mutableStateOf(0) }
    var pageBitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }

    var pfd by remember(uri) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember(uri) { mutableStateOf<PdfRenderer?>(null) }

    DisposableEffect(uri) {
        onDispose {
            renderer?.close()
            pfd?.close()
        }
    }

    LaunchedEffect(uri) {
        loading = true
        error = null
        try {
            withContext(Dispatchers.IO) {
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
                if (descriptor == null) {
                    error = "Could not open this file."
                } else {
                    pfd = descriptor
                    val r = PdfRenderer(descriptor)
                    renderer = r
                    pageCount = r.pageCount
                }
            }
        } catch (e: Exception) {
            error = "Could not open this PDF: ${e.message}"
        }
        loading = false
    }

    fun renderPage(index: Int) {
        val r = renderer ?: return
        if (index < 0 || index >= r.pageCount) return
        val page = r.openPage(index)
        val bitmap = Bitmap.createBitmap(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        pageBitmap = bitmap
    }

    LaunchedEffect(renderer, currentPage) {
        if (renderer != null) {
            withContext(Dispatchers.IO) { renderPage(currentPage) }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Text(
                        title,
                        color = Color.White,
                        fontSize = 14.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )
                    if (pageCount > 0) {
                        Text("${currentPage + 1} / $pageCount", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        loading -> CircularProgressIndicator(color = Color.White)
                        error != null -> Text(error ?: "Error", color = Color.White, modifier = Modifier.padding(24.dp))
                        pageBitmap != null -> Image(
                            bitmap = pageBitmap!!.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().padding(8.dp)
                        )
                        else -> CircularProgressIndicator(color = Color.White)
                    }
                }
                if (pageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (currentPage > 0) currentPage -= 1 }, enabled = currentPage > 0) {
                            Icon(Icons.Default.NavigateBefore, contentDescription = "Previous page", tint = if (currentPage > 0) Color.White else Color.White.copy(alpha = 0.3f))
                        }
                        Text("Page ${currentPage + 1} of $pageCount", color = Color.White.copy(alpha = 0.85f))
                        IconButton(onClick = { if (currentPage < pageCount - 1) currentPage += 1 }, enabled = currentPage < pageCount - 1) {
                            Icon(Icons.Default.NavigateNext, contentDescription = "Next page", tint = if (currentPage < pageCount - 1) Color.White else Color.White.copy(alpha = 0.3f))
                        }
                    }
                }
            }
        }
    }
}

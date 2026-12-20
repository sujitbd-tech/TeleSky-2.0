package com.mytelecloud.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Small 40dp thumbnail for a duplicate-group row: a decoded photo preview when available,
 *  otherwise a plain emoji icon by file type — just enough to tell copies apart at a glance. */
@Composable
private fun DuplicateItemThumbnail(item: CloudFileItem) {
    val previewPaths by TelegramAuthManager.imagePreviewPaths.collectAsState()
    LaunchedEffect(item.id, item.previewFileId, item.type) {
        if (item.type == "Photos") item.previewFileId?.let { TelegramAuthManager.loadImagePreview(it) }
    }
    val thumbnailPath = if (item.type == "Photos") previewPaths[item.previewFileId] else null
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = thumbnailPath) {
        value = thumbnailPath?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    Box(
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap!!, contentDescription = null, modifier = Modifier.size(40.dp))
        } else {
            Text(
                when (item.type) {
                    "Photos" -> "🖼️"
                    "Videos" -> "🎬"
                    "Audio" -> "🎵"
                    "Documents" -> "📄"
                    else -> "📁"
                },
                fontSize = 16.sp
            )
        }
    }
}

/**
 * Finds files that were uploaded more than once (same name + same size) in the current
 * storage channel, and lets the user delete the extra copies to free up space. The oldest
 * copy of each group is kept by default; the user can change that before deleting.
 */
@Composable
internal fun DuplicateFinderCard() {
    val files by TelegramAuthManager.cloudFiles.collectAsState()
    val selectedChannel by TelegramChannelManager.selectedChannel.collectAsState()
    var deleting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    val groups = remember(files) {
        files.filter { it.messageId > 0L }
            .groupBy { it.name.trim().lowercase(Locale.ROOT) to it.sizeBytes }
            .values
            .filter { it.size > 1 }
            .map { group -> group.sortedBy { it.dateSeconds } }
    }

    var selected by remember(groups) {
        mutableStateOf(groups.flatMap { group -> group.drop(1).map { it.messageId } }.toSet())
    }

    val totalDuplicateFiles = groups.sumOf { it.size - 1 }
    val freedBytes = groups.sumOf { group -> group.drop(1).sumOf { it.sizeBytes } }

    Column(modifier = Modifier.fillMaxWidth().heightIn(min = 300.dp)) {
        Text("DUPLICATE FINDER", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            if (groups.isEmpty()) {
                "No duplicate files found in this storage channel — looks clean!"
            } else {
                "Found $totalDuplicateFiles duplicate ${if (totalDuplicateFiles == 1) "copy" else "copies"} " +
                    "across ${groups.size} ${if (groups.size == 1) "file" else "files"} • " +
                    "${formatCloudFileSize(freedBytes)} can be freed"
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp
        )
        Spacer(Modifier.height(14.dp))

        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
        }

        groups.forEach { group ->
            val keptItem = group.first()
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DuplicateItemThumbnail(keptItem)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(keptItem.name, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1)
                            Text(
                                "${group.size} copies • ${formatCloudFileSize(keptItem.sizeBytes)} each",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.5.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    group.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable(enabled = index != 0) {
                                    selected = if (item.messageId in selected) selected - item.messageId else selected + item.messageId
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (index == 0) {
                                Icon(
                                    Icons.Default.CheckCircle, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Checkbox(
                                    checked = item.messageId in selected,
                                    onCheckedChange = { checked -> selected = if (checked) selected + item.messageId else selected - item.messageId }
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            if (item.type == "Photos") {
                                DuplicateItemThumbnail(item)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                if (index == 0) {
                                    "Keep this one (oldest copy)"
                                } else {
                                    "Uploaded " + SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(item.dateSeconds * 1000L))
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        }

        if (groups.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val channel = selectedChannel
                    when {
                        channel == null -> message = "Choose a storage channel first."
                        selected.isEmpty() -> message = "Nothing selected to delete."
                        else -> {
                            deleting = true
                            message = ""
                            TelegramAuthManager.deleteCloudMessages(channel.chatId, selected.toList()) { ok, result ->
                                deleting = false
                                message = result
                                if (ok) selected = emptySet()
                            }
                        }
                    }
                },
                enabled = !deleting && selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (deleting) {
                    CircularProgressIndicator(modifier = Modifier.height(18.dp))
                } else {
                    Text("Delete ${selected.size} Selected ${if (selected.size == 1) "Copy" else "Copies"}")
                }
            }
        }
    }
}

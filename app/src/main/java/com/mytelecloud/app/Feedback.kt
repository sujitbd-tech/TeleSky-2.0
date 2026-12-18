package com.mytelecloud.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FeedbackAccent = Color(0xFF6F93FF)

/**
 * An in-app chat with the developer: the first message explains the issue, and from then
 * on it behaves like a normal two-way conversation, including the developer's live
 * online/offline presence.
 */
@Composable
internal fun FeedbackCard() {
    val messages by TelegramAuthManager.feedbackMessages.collectAsState()
    val presence by TelegramAuthManager.feedbackOnlineStatus.collectAsState()
    val loading by TelegramAuthManager.feedbackLoading.collectAsState()
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        TelegramAuthManager.openFeedbackChat { _, failure -> if (failure != null) error = failure }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 420.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("HELP & FEEDBACK", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    when (presence) {
                        "online" -> "● Online"
                        "offline" -> "Offline"
                        else -> "Chat with the developer"
                    },
                    color = if (presence == "online") Color(0xFF7BE0A8) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            if (loading) CircularProgressIndicator(modifier = Modifier.height(18.dp), color = FeedbackAccent)
        }
        Spacer(Modifier.height(12.dp))

        if (messages.isEmpty() && !loading) {
            Text(
                "Describe a bug or share an idea below — it sends as a normal Telegram message, and replies show up right here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(12.dp))
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    FeedbackBubble(
                        message = message,
                        onDelete = {
                            TelegramAuthManager.deleteFeedbackMessage(message.id, message.fromMe) { ok, failure ->
                                if (!ok) error = failure ?: "Could not delete the message."
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (error.isNotBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it; error = "" },
                enabled = !sending,
                placeholder = { Text(if (messages.isEmpty()) "Describe the problem or your idea…" else "Message…") },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                enabled = !sending && draft.isNotBlank(),
                onClick = {
                    val text = draft
                    sending = true
                    error = ""
                    TelegramAuthManager.sendFeedbackMessage(text) { ok, failure ->
                        sending = false
                        if (ok) draft = "" else error = failure ?: "Could not send. Please try again."
                    }
                }
            ) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp), color = FeedbackAccent)
                } else {
                    Icon(Icons.Default.Send, contentDescription = "Send", tint = FeedbackAccent)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeedbackBubble(message: FeedbackChatMessage, onDelete: () -> Unit) {
    val bubbleColor = if (message.fromMe) FeedbackAccent else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (message.fromMe) Color.White else MaterialTheme.colorScheme.onSurface
    val alignment = if (message.fromMe) Alignment.CenterEnd else Alignment.CenterStart
    val shape = if (message.fromMe) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Column(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .background(bubbleColor, shape)
                .combinedClickable(onClick = {}, onLongClick = { showDeleteConfirm = true })
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(message.text, color = textColor, fontSize = 13.5.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(3.dp))
            Text(
                SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.date * 1000L)),
                color = textColor.copy(alpha = 0.65f), fontSize = 10.sp, fontWeight = FontWeight.Normal
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete message?") },
            text = {
                Text(
                    if (message.fromMe) {
                        "This deletes it for both you and the developer, just like deleting a message in Telegram."
                    } else {
                        "This only removes it from your view here — it won't affect the developer's copy."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

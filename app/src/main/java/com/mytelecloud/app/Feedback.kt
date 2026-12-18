package com.mytelecloud.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val FeedbackAccent = Color(0xFF6F93FF)

/** Lets someone send a bug report or suggestion straight to the developer's Telegram as a DM. */
@Composable
internal fun FeedbackCard() {
    var message by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf("") }
    var sentOk by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("HELP & FEEDBACK", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Found a bug, or have an idea? Send it directly — it arrives as a normal Telegram message, and you can get a reply there.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(14.dp))
            if (sentOk) {
                Text("✓ Sent! Check your Telegram chats for a reply.", color = Color(0xFF7BE0A8), fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            } else {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it; resultMessage = "" },
                    enabled = !sending,
                    placeholder = { Text("Describe the problem or your idea…") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp)
                )
                if (resultMessage.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(resultMessage, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    enabled = !sending && message.isNotBlank(),
                    onClick = {
                        sending = true
                        resultMessage = ""
                        TelegramAuthManager.sendFeedback(message) { ok, error ->
                            sending = false
                            if (ok) {
                                sentOk = true
                                message = ""
                            } else {
                                resultMessage = error ?: "Could not send. Please try again."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FeedbackAccent, contentColor = Color.White)
                ) {
                    if (sending) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.height(18.dp))
                    } else {
                        Text("Send", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

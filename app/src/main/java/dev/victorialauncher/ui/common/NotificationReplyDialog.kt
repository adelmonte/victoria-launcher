// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.ui.common

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import dev.victorialauncher.R
import dev.victorialauncher.media.NotificationCountBus
import dev.victorialauncher.media.NotificationLine

/** Writes a direct reply through the notification's own RemoteInput action. */
@Composable
fun NotificationReplyDialog(line: NotificationLine, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var reply by remember(line.key) { mutableStateOf("") }
    val focus = remember { FocusRequester() }

    fun send() {
        if (reply.isBlank()) return
        if (NotificationCountBus.reply(line, reply)) {
            onDismiss()
        } else {
            Toast.makeText(context, R.string.notification_reply_failed, Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notification_reply_title)) },
        text = {
            Column {
                // Capped, or a long message leaves the field no room.
                Text(line.text, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    label = { Text(stringResource(R.string.notification_reply_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus),
                )
                // Inside the dialog's own content, which is composed after the caller's: asked
                // from outside, the field is not there yet to take the focus.
                LaunchedEffect(line.key) { runCatching { focus.requestFocus() } }
            }
        },
        confirmButton = {
            TextButton(enabled = reply.isNotBlank(), onClick = { send() }) {
                Text(stringResource(R.string.notification_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

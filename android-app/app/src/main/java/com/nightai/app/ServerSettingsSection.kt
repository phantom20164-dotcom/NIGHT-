package com.nightai.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ServerSettings(
    context: Context,
    onClose: () -> Unit
) {
    var url by remember {
        mutableStateOf(Config.serverUrl(context))
    }

    var token by remember {
        mutableStateOf(Config.token(context))
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text("NIGHT AI - Server Settings")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Server URL") },
                    placeholder = {
                        Text("https://your-server.vercel.app")
                    },
                    singleLine = true
                )

                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("APP_TOKEN") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    Config.save(context, url, token)
                    onClose()
                }
            ) {
                Text("SAVE")
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) {
                Text("CANCEL")
            }
        }
    )
}

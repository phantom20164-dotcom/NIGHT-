package com.nightai.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

    var error by remember {
        mutableStateOf("")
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
                    onValueChange = {
                        url = it
                        error = ""
                    },
                    label = {
                        Text("Server URL")
                    },
                    placeholder = {
                        Text("https://your-server.vercel.app")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = token,
                    onValueChange = {
                        token = it
                        error = ""
                    },
                    label = {
                        Text("APP_TOKEN")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error.isNotBlank()) {
                    Text(error)
                }
            }
        },

        confirmButton = {
            TextButton(
                onClick = {
                    val cleanUrl = url.trim()
                    val cleanToken = token.trim()

                    if (!cleanUrl.startsWith("https://")) {
                        error = "Valid HTTPS Server URL डालें"
                    } else if (cleanToken.isBlank()) {
                        error = "APP_TOKEN खाली नहीं हो सकता"
                    } else {
                        Config.save(
                            context,
                            cleanUrl,
                            cleanToken
                        )
                        onClose()
                    }
                }
            ) {
                Text("SAVE")
            }
        },

        dismissButton = {
            TextButton(
                onClick = onClose
            ) {
                Text("CANCEL")
            }
        }
    )
}

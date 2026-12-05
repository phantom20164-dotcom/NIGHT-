package com.nightai.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun ServerSettingsSection() {

    val context = LocalContext.current

    var url by remember {
        mutableStateOf(
            Config.serverUrl(context)
                .ifBlank { ServerPrefs.DEFAULT_URL }
        )
    }

    var token by remember {
        mutableStateOf(Config.token(context))
    }

    var message by remember {
        mutableStateOf("")
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SERVER CONNECTION")

        OutlinedTextField(
            value = url,
            onValueChange = {
                url = it
                message = ""
            },
            label = { Text("Server URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = token,
            onValueChange = {
                token = it
                message = ""
            },
            label = { Text("APP_TOKEN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val cleanUrl = url.trim().trimEnd('/')
                val cleanToken = token.trim()

                message = when {
                    !cleanUrl.startsWith("https://") ->
                        "Valid HTTPS URL डालें।"

                    cleanToken.isBlank() ->
                        "APP_TOKEN खाली नहीं हो सकता।"

                    else -> {
                        Config.save(
                            context,
                            cleanUrl,
                            cleanToken
                        )
                        "Server settings सेव हो गईं।"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("सेव करें")
        }

        if (message.isNotBlank()) {
            Text(message)
        }

        Text("Server settings इसी फोन में सेव होती हैं।")
    }
}

package com.nightai.app

import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class NightModelPicker(
    private val activity: ComponentActivity,
    private val onResult: (String) -> Unit
) {

    private var importing = false

    private val launcher =
        activity.registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->

            if (uri != null && !importing) {

                importing = true
                onResult("Model import हो रहा है...")

                Thread {

                    val result = try {

                        val path = NightModelImporter(activity)
                            .importModel(uri)

                        "Model import सफल: $path"

                    } catch (e: Exception) {

                        "Import failed: ${e.message}"
                    }

                    activity.runOnUiThread {
                        importing = false
                        onResult(result)
                    }

                }.start()
            }
        }

    fun open() {

        if (!importing) {
            launcher.launch(arrayOf("*/*"))
        }
    }
}

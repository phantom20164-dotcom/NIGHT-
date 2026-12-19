
package com.nightai.app

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import java.io.File
import java.io.FileOutputStream

class NightModelPicker(
    private val activity: ComponentActivity,
    private val onMessage: (String) -> Unit
) {

    private val modelManager =
        NightOfflineModelManager(activity.applicationContext)

    private val picker =
        activity.registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                importModel(uri)
            } else {
                onMessage("Model Import रद्द कर दिया गया।")
            }
        }

    fun open() {
        try {
            picker.launch(arrayOf("*/*"))
        } catch (e: Exception) {
            onMessage("Model Picker नहीं खुल पाया।")
        }
    }

    private fun importModel(uri: Uri) {

        val resolver = activity.contentResolver

        try {
            val name = getFileName(uri)

            if (!name.endsWith(".litertlm", true)) {
                onMessage(
                    "गलत फाइल है। केवल .litertlm Model चुनें।"
                )
                return
            }

            val directory = modelManager.getModelDirectory()

            if (!directory.exists() && !directory.mkdirs()) {
                onMessage("Model Folder नहीं बनाया जा सका।")
                return
            }

            val target = File(directory, name)
            val temp = File(directory, "$name.importing")
            val backup = File(directory, "$name.backup")

            if (temp.exists()) temp.delete()

            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output ->
                    input.copyTo(output, 1024 * 1024)
                    output.fd.sync()
                }
            } ?: run {
                onMessage("चुनी गई फाइल पढ़ी नहीं जा सकी।")
                return
            }

            if (!temp.exists() || temp.length() <= 0L) {
                temp.delete()
                onMessage("Model फाइल खाली या खराब है।")
                return
            }

            if (backup.exists()) backup.delete()

            if (target.exists() && !target.renameTo(backup)) {
                temp.delete()
                onMessage("पुराना Model सुरक्षित नहीं हो पाया।")
                return
            }

            if (!temp.renameTo(target)) {
                if (backup.exists()) {
                    backup.renameTo(target)
                }

                temp.delete()
                onMessage("Model को सुरक्षित नहीं किया जा सका।")
                return
            }

            backup.delete()

            val info = modelManager.getModelInfo(name)

            if (info?.status != NightModelStatus.AVAILABLE) {
                target.delete()
                onMessage("Model Validation असफल हुई।")
                return
            }

            onMessage(
                "NIGHT AI Model सफलतापूर्वक Import हो गया: $name"
            )

        } catch (e: Exception) {
            onMessage(
                "Model Import Error: ${e.message ?: "Unknown Error"}"
            )
        }
    }

    private fun getFileName(uri: Uri): String {

        var name = "night_model.litertlm"

        activity.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->

            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(
                    OpenableColumns.DISPLAY_NAME
                )

                if (index >= 0) {
                    name = cursor.getString(index)
                        ?: name
                }
            }
        }

        name = name.substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()

        return name
    }
}

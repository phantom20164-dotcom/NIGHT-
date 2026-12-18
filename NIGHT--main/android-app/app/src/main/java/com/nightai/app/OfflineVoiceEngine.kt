private fun listen() {
    if (!running || speaking) return

    try {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            sys("Speech Recognition उपलब्ध नहीं है")
            toast("फोन में Speech Recognition सेवा उपलब्ध नहीं है।")
            listenLater(3000)
            return
        }

        if (recognizer == null) {
            recognizer = if (
                preferOffline &&
                !offlineBroken &&
                android.os.Build.VERSION.SDK_INT >=
                    android.os.Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }

            recognizer?.setRecognitionListener(listener)
        }

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                "hi-IN"
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                "hi-IN"
            )
            putExtra(
                RecognizerIntent.EXTRA_PREFER_OFFLINE,
                preferOffline && !offlineBroken
            )
            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                false
            )
            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                1
            )
            putExtra(
                RecognizerIntent.EXTRA_CALLING_PACKAGE,
                context.packageName
            )
        }

        recognizer?.startListening(intent)

    } catch (e: Exception) {
        sys("Voice Recognition शुरू नहीं हो पाया")
        recognizer?.runCatching {
            cancel()
            destroy()
        }
        recognizer = null
        listenLater(1000)
    }
}

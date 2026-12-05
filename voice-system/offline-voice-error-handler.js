
/* =========================================
   NIGHT AI - VOICE ERROR HANDLER
   Version 1.0
   ========================================= */

(function () {
    "use strict";

    const ErrorHandler = {

        errors: [],
        maxErrors: 100,

        // Error descriptions
        descriptions: {
            "no-speech": "No voice detected.",
            "audio-capture": "Microphone unavailable.",
            "not-allowed": "Microphone permission denied.",
            "network": "Network connection failed.",
            "service-not-allowed": "Voice service unavailable.",
            "OFFLINE_ENGINE_UNAVAILABLE":
                "Offline speech engine unavailable.",
            "OFFLINE_LANGUAGE_NOT_AVAILABLE":
                "Offline language pack unavailable.",
            "ONLINE_VOICE_FAILED":
                "Online voice engine failed.",
            "NO_VOICE_ENGINE_AVAILABLE":
                "No voice engine available.",
            "VOICE_START_FAILED":
                "Voice could not be started.",
            "SPEECH_OUTPUT_UNAVAILABLE":
                "Speech output unavailable."
        },

        // Record an error
        record(code, details = "") {

            const error = {
                code: String(code || "UNKNOWN_ERROR"),
                message:
                    this.descriptions[code] ||
                    "Unknown voice error.",
                details: String(details),
                time: new Date().toISOString()
            };

            this.errors.unshift(error);

            if (this.errors.length > this.maxErrors) {
                this.errors.pop();
            }

            console.error(
                "[NIGHT AI VOICE ERROR]",
                error
            );

            return error;
        },

        // Get all errors
        getAll() {
            return this.errors.slice();
        },

        // Get latest error
        getLatest() {
            return this.errors[0] || null;
        },

        // Clear error history
        clear() {
            this.errors = [];
        },

        // Count errors
        count() {
            return this.errors.length;
        },

        // Export diagnostic report
        exportReport() {

            return JSON.stringify(
                this.errors,
                null,
                2
            );
        }

    };

    window.NIGHTVoiceErrorHandler = ErrorHandler;

})();

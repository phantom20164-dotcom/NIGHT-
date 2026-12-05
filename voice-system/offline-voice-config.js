
/* =====================================
   NIGHT AI
   OFFLINE VOICE CONFIGURATION
   Version 1.0
   ===================================== */

(function () {
    "use strict";

    window.NIGHTVoiceConfig = {

        appName: "NIGHT AI",

        version: "1.0",

        // Default language
        language: "hi-IN",

        // Voice modes
        modes: {
            offline: true,
            online: true,
            automaticSwitch: true
        },

        // Offline recognition
        offline: {
            enabled: true,
            processLocally: true,
            continuous: false,
            interimResults: false,
            language: "hi-IN"
        },

        // Online voice
        online: {
            enabled: true,
            fallback: true
        },

        // Voice output
        speech: {
            enabled: true,
            rate: 1,
            pitch: 1,
            volume: 1
        },

        // Error handling
        errors: {
            enabled: true,
            showErrorCode: true,
            retryLimit: 2
        },

        // Privacy
        privacy: {
            saveVoiceRecordings: false,
            saveTemporaryAudio: false,
            diagnosticLogs: true
        },

        // Single app configuration
        application: {
            singleApp: true,
            separateApk: false,
            preserveHomeScreen: true,
            preserveSingleTap: true,
            preserveDoubleTap: true
        }

    };

})();

/* =====================================
   NIGHT AI - OFFLINE VOICE ENGINE
   Version: 1.0
   ===================================== */

(function () {
    "use strict";

    const NIGHTOfflineVoice = {

        recognition: null,
        isListening: false,
        isSpeaking: false,
        mode: "offline",

        config: {
            language: "hi-IN",
            continuous: false,
            interimResults: false
        },

        // Check available voice engines
        async check() {

            const result = {
                offlineRecognition: false,
                speechOutput: false,
                nativeEngine: false
            };

            // Check Android native bridge
            if (window.NIGHTAI_NATIVE) {
                result.nativeEngine = true;
            }

            // Check on-device browser recognition
            const SpeechRecognition =
                window.SpeechRecognition ||
                window.webkitSpeechRecognition;

            if (SpeechRecognition) {
                try {
                    if (typeof SpeechRecognition.available === "function") {
                        const availability =
                            await SpeechRecognition.available({
                                langs: [this.config.language],
                                processLocally: true
                            });

                        result.offlineRecognition =
                            availability === "available";
                    }
                } catch (error) {
                    console.warn(
                        "Offline recognition check:",
                        error
                    );
                }
            }

            // Check speech output
            result.speechOutput =
                "speechSynthesis" in window;

            return result;
        },

        // Start offline listening
        async listen(callbacks = {}) {

            this.stop();

            const SpeechRecognition =
                window.SpeechRecognition ||
                window.webkitSpeechRecognition;

            if (!SpeechRecognition) {
                callbacks.onerror?.(
                    "OFFLINE_ENGINE_UNAVAILABLE"
                );
                return false;
            }

            try {

                const available =
                    await this.check();

                if (!available.offlineRecognition) {
                    callbacks.onerror?.(
                        "OFFLINE_LANGUAGE_NOT_AVAILABLE"
                    );
                    return false;
                }

                const engine = new SpeechRecognition();

                engine.lang = this.config.language;
                engine.continuous = false;
                engine.interimResults = false;

                // Request on-device processing
                engine.processLocally = true;

                engine.onstart = () => {
                    this.isListening = true;
                    callbacks.onstart?.();
                };

                engine.onresult = (event) => {

                    const transcript =
                        event.results[0][0].transcript;

                    callbacks.onresult?.(transcript);
                };

                engine.onerror = (event) => {

                    this.isListening = false;

                    callbacks.onerror?.(
                        event.error || "VOICE_ERROR"
                    );
                };

                engine.onend = () => {
                    this.isListening = false;
                    callbacks.onend?.();
                };

                this.recognition = engine;
                engine.start();

                return true;

            } catch (error) {

                this.isListening = false;

                callbacks.onerror?.(
                    error.message || "VOICE_START_FAILED"
                );

                return false;
            }
        },

        // Speak a reply
        speak(text, callbacks = {}) {

            this.stopSpeaking();

            if (!text || !("speechSynthesis" in window)) {
                callbacks.onerror?.(
                    "SPEECH_OUTPUT_UNAVAILABLE"
                );
                return false;
            }

            const utterance =
                new SpeechSynthesisUtterance(text);

            utterance.lang = this.config.language;
            utterance.rate = 1;
            utterance.pitch = 1;

            utterance.onstart = () => {
                this.isSpeaking = true;
                callbacks.onstart?.();
            };

            utterance.onend = () => {
                this.isSpeaking = false;
                callbacks.onend?.();
            };

            utterance.onerror = (event) => {
                this.isSpeaking = false;
                callbacks.onerror?.(event.error);
            };

            speechSynthesis.speak(utterance);

            return true;
        },

        // Stop listening
        stop() {

            if (this.recognition) {
                try {
                    this.recognition.abort();
                } catch (error) {
                    console.warn(error);
                }
            }

            this.isListening = false;
        },

        // Stop speaking
        stopSpeaking() {

            if ("speechSynthesis" in window) {
                speechSynthesis.cancel();
            }

            this.isSpeaking = false;
        },

        // Change language
        setLanguage(language) {
            this.config.language = language;
        }
    };

    // Make engine available to NIGHT AI
    window.NIGHTOfflineVoice = NIGHTOfflineVoice;

})();
              

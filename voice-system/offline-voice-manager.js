
/* =========================================
   NIGHT AI - OFFLINE VOICE MANAGER
   Version 1.0
   ========================================= */

(function () {
    "use strict";

    const Manager = {

        mode: "offline",
        active: false,
        onlineAdapter: null,

        config: window.NIGHTVoiceConfig || {
            language: "hi-IN",
            modes: {
                offline: true,
                online: true,
                automaticSwitch: true
            }
        },

        // Initialize voice manager
        initialize() {

            window.addEventListener(
                "online",
                () => this.checkConnection()
            );

            window.addEventListener(
                "offline",
                () => this.checkConnection()
            );

            this.checkConnection();

            console.log(
                "NIGHT AI Voice Manager Ready"
            );
        },

        // Check internet connection
        checkConnection() {

            if (navigator.onLine) {

                this.mode = "online";

            } else {

                this.mode = "offline";
            }

            return this.mode;
        },

        // Set online voice adapter
        setOnlineAdapter(adapter) {

            if (
                adapter &&
                typeof adapter.listen === "function"
            ) {
                this.onlineAdapter = adapter;
                return true;
            }

            return false;
        },

        // Start voice communication
        async start(callbacks = {}) {

            if (this.active) {
                return false;
            }

            this.active = true;

            callbacks.onstatus?.(
                "VOICE_STARTING"
            );

            // Try offline voice first
            if (
                this.config.modes.offline &&
                window.NIGHTOfflineVoice
            ) {

                const offlineStarted =
                    await window.NIGHTOfflineVoice.listen({

                        onstart: () => {
                            this.mode = "offline";

                            callbacks.onstatus?.(
                                "OFFLINE_LISTENING"
                            );
                        },

                        onresult: (text) => {

                            callbacks.onresult?.(text);
                        },

                        onerror: (error) => {

                            callbacks.onerror?.(error);
                        },

                        onend: () => {

                            this.active = false;

                            callbacks.onend?.();
                        }
                    });

                if (offlineStarted) {
                    return true;
                }
            }

            // Try existing online voice adapter
            if (
                navigator.onLine &&
                this.config.modes.online &&
                this.onlineAdapter
            ) {

                try {

                    this.mode = "online";

                    const result =
                        await this.onlineAdapter.listen({

                            onresult: (text) => {
                                callbacks.onresult?.(text);
                            },

                            onerror: (error) => {
                                callbacks.onerror?.(error);
                            },

                            onend: () => {
                                this.active = false;
                                callbacks.onend?.();
                            }
                        });

                    if (result !== false) {
                        callbacks.onstatus?.(
                            "ONLINE_LISTENING"
                        );

                        return true;
                    }

                } catch (error) {

                    callbacks.onerror?.(
                        "ONLINE_VOICE_FAILED"
                    );
                }
            }

            this.active = false;

            callbacks.onerror?.(
                "NO_VOICE_ENGINE_AVAILABLE"
            );

            return false;
        },

        // Stop communication
        stop() {

            if (window.NIGHTOfflineVoice) {
                window.NIGHTOfflineVoice.stop();
            }

            if (this.onlineAdapter &&
                typeof this.onlineAdapter.stop === "function") {

                this.onlineAdapter.stop();
            }

            this.active = false;
        },

        // Speak response
        speak(text, callbacks = {}) {

            if (window.NIGHTOfflineVoice) {

                return window.NIGHTOfflineVoice.speak(
                    text,
                    callbacks
                );
            }

            callbacks.onerror?.(
                "SPEECH_ENGINE_UNAVAILABLE"
            );

            return false;
        },

        // Current mode
        getMode() {

            return this.mode;
        }

    };

    window.NIGHTVoiceManager = Manager;

    Manager.initialize();

})();

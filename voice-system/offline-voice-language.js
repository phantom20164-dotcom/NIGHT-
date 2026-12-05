
/*
  NIGHT AI - Voice Language Module
  Supports Hindi and English language selection.
  This file does not modify the Home Screen or tap controls.
*/

(function () {
  "use strict";

  const NIGHTVoiceLanguage = {
    currentLanguage: "hi-IN",

    supportedLanguages: {
      hindi: "hi-IN",
      english: "en-IN"
    },

    setLanguage(language) {
      const selected = String(language || "").toLowerCase();

      if (selected === "hindi" || selected === "hi" || selected === "hi-in") {
        this.currentLanguage = "hi-IN";
      } else if (
        selected === "english" ||
        selected === "en" ||
        selected === "en-in"
      ) {
        this.currentLanguage = "en-IN";
      } else {
        return {
          success: false,
          message: "Language not supported"
        };
      }

      return {
        success: true,
        language: this.currentLanguage
      };
    },

    getLanguage() {
      return this.currentLanguage;
    },

    getSupportedLanguages() {
      return { ...this.supportedLanguages };
    }
  };

  window.NIGHTVoiceLanguage = NIGHTVoiceLanguage;
})();

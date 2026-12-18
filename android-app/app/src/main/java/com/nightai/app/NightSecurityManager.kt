
package com.nightai.app

import java.security.MessageDigest
import java.security.SecureRandom

data class NightSecurityResult(
    val isValid: Boolean,
    val message: String
)

class NightSecurityManager {

    private val secureRandom = SecureRandom()

    fun validateInput(
        input: String,
        maxLength: Int = 10000
    ): NightSecurityResult {

        if (input.isBlank()) {
            return NightSecurityResult(
                false,
                "Input cannot be empty."
            )
        }

        if (input.length > maxLength) {
            return NightSecurityResult(
                false,
                "Input exceeds the allowed length."
            )
        }

        if (input.contains('\u0000')) {
            return NightSecurityResult(
                false,
                "Input contains an invalid character."
            )
        }

        return NightSecurityResult(
            true,
            "Input is valid."
        )
    }

    fun sanitizeFileName(name: String): String {
        return name.trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .take(100)
            .trim('.')
    }

    fun generateSecureToken(
        length: Int = 32
    ): String {
        val safeLength = length.coerceIn(16, 128)
        val bytes = ByteArray(safeLength)

        secureRandom.nextBytes(bytes)

        return bytes.joinToString("") {
            "%02x".format(it)
        }
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))

        return digest.joinToString("") {
            "%02x".format(it)
        }
    }

    fun checkPasswordStrength(
        password: String
    ): NightSecurityResult {

        if (password.length < 8) {
            return NightSecurityResult(
                false,
                "Use at least 8 characters."
            )
        }

        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        val hasSpecial = password.any { !it.isLetterOrDigit() }

        if (!hasLetter || !hasDigit || !hasSpecial) {
            return NightSecurityResult(
                false,
                "Include letters, numbers and a special character."
            )
        }

        return NightSecurityResult(
            true,
            "Password meets the basic strength checks."
        )
    }

    fun maskSensitiveText(
        value: String,
        visibleCharacters: Int = 4
    ): String {
        if (value.isBlank()) return ""

        val visible = visibleCharacters.coerceIn(0, value.length)

        if (value.length <= visible) {
            return "*".repeat(value.length)
        }

        return "*".repeat(value.length - visible) +
                value.takeLast(visible)
    }

    fun isSafeUrl(url: String): Boolean {
        return try {
            val uri = android.net.Uri.parse(url)

            uri.scheme.equals("https", ignoreCase = true) &&
                    !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }
}

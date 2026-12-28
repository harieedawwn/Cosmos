package app.absentmotion.library

import java.security.MessageDigest

internal fun sha256String(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

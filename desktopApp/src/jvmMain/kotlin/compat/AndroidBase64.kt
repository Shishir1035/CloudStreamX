@file:Suppress("unused", "FunctionName", "MemberVisibilityCanBePrivate")

package android.util

import java.util.Base64 as JBase64

/** android.util.Base64 with Android's flag semantics (default output wraps at 76 columns and ends with a newline). */
object Base64 {
    const val DEFAULT = 0
    const val NO_PADDING = 1
    const val NO_WRAP = 2
    const val CRLF = 4
    const val URL_SAFE = 8
    const val NO_CLOSE = 16

    @JvmStatic fun encodeToString(input: ByteArray, flags: Int): String = String(encode(input, flags), Charsets.ISO_8859_1)

    @JvmStatic fun encodeToString(input: ByteArray, offset: Int, len: Int, flags: Int): String = String(encode(input, offset, len, flags), Charsets.ISO_8859_1)

    @JvmStatic fun encode(input: ByteArray, flags: Int): ByteArray = encode(input, 0, input.size, flags)

    @JvmStatic fun encode(input: ByteArray, offset: Int, len: Int, flags: Int): ByteArray {
        var enc = if (flags and URL_SAFE != 0) JBase64.getUrlEncoder() else JBase64.getEncoder()
        if (flags and NO_PADDING != 0) enc = enc.withoutPadding()
        val text = String(enc.encode(input.copyOfRange(offset, offset + len)), Charsets.ISO_8859_1)
        if (flags and NO_WRAP != 0) return text.toByteArray(Charsets.ISO_8859_1)
        val newline = if (flags and CRLF != 0) "\r\n" else "\n"
        return (text.chunked(76).joinToString(newline) + if (text.isNotEmpty()) newline else "").toByteArray(Charsets.ISO_8859_1)
    }

    @JvmStatic fun decode(str: String, flags: Int): ByteArray = decode(str.toByteArray(Charsets.ISO_8859_1), flags)

    @JvmStatic fun decode(input: ByteArray, flags: Int): ByteArray = decode(input, 0, input.size, flags)

    @JvmStatic fun decode(input: ByteArray, offset: Int, len: Int, flags: Int): ByteArray {
        // Android tolerates whitespace and missing padding in either alphabet
        val clean = String(input, offset, len, Charsets.ISO_8859_1).filterNot { it.isWhitespace() }
        val dec = if (flags and URL_SAFE != 0 || clean.any { it == '-' || it == '_' }) JBase64.getUrlDecoder() else JBase64.getDecoder()
        return try {
            dec.decode(clean)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("bad base-64", e)
        }
    }
}

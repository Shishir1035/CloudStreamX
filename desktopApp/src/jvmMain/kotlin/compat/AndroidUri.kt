@file:Suppress("unused", "FunctionName", "MemberVisibilityCanBePrivate")

package android.net

import java.net.URLDecoder
import java.net.URLEncoder

/** android.net.Uri for the parts extensions use: parsing, query parameters, path segments and Builder. */
open class Uri protected constructor(private val text: String) {
    private val parts = PATTERN.matchEntire(text)!!.groupValues
    // groups: 2 scheme, 4 authority, 5 path, 7 query, 9 fragment
    private fun group(i: Int, present: Int): String? = if (parts[present].isEmpty() && !text.contains(marker(i))) null else parts[i]
    private fun marker(i: Int) = when (i) { 2 -> ":"; 4 -> "//"; 7 -> "?"; else -> "#" }

    open fun getScheme(): String? = parts[2].ifEmpty { null }
    open fun getAuthority(): String? = if (parts[3].isNotEmpty()) parts[4] else null
    open fun getEncodedAuthority(): String? = getAuthority()
    open fun getHost(): String? = getAuthority()?.substringAfterLast('@')?.let { if (it.startsWith("[")) it.substringBefore(']') + "]" else it.substringBeforeLast(':', it) }?.ifEmpty { null }
    open fun getPort(): Int = getAuthority()?.substringAfterLast('@')?.takeIf { !it.endsWith("]") }?.substringAfterLast(':', "")?.toIntOrNull() ?: -1
    open fun getUserInfo(): String? = getAuthority()?.takeIf { '@' in it }?.substringBeforeLast('@')
    open fun getEncodedPath(): String? = parts[5].ifEmpty { null }
    open fun getPath(): String? = getEncodedPath()?.let(::dec)
    open fun getEncodedQuery(): String? = if (parts[6].isNotEmpty()) parts[7] else null
    open fun getQuery(): String? = getEncodedQuery()?.let(::dec)
    open fun getEncodedFragment(): String? = if (parts[8].isNotEmpty()) parts[9] else null
    open fun getFragment(): String? = getEncodedFragment()?.let(::dec)
    open fun isAbsolute(): Boolean = getScheme() != null
    open fun isRelative(): Boolean = !isAbsolute()
    open fun isHierarchical(): Boolean = !isAbsolute() || (getEncodedPath()?.startsWith("/") == true) || getAuthority() != null
    open fun isOpaque(): Boolean = !isHierarchical()

    open fun getPathSegments(): List<String> = getEncodedPath()?.split('/')?.filter { it.isNotEmpty() }?.map(::dec).orEmpty()
    open fun getLastPathSegment(): String? = getPathSegments().lastOrNull()

    private fun queryPairs(): List<Pair<String, String>> = getEncodedQuery()?.split('&')?.filter { it.isNotEmpty() }?.map { kv ->
        URLDecoder.decode(kv.substringBefore('='), "UTF-8") to URLDecoder.decode(kv.substringAfter('=', ""), "UTF-8")
    }.orEmpty()

    open fun getQueryParameterNames(): Set<String> = queryPairs().map { it.first }.toCollection(LinkedHashSet())
    open fun getQueryParameters(key: String): List<String> = queryPairs().filter { it.first == key }.map { it.second }
    open fun getQueryParameter(key: String): String? = queryPairs().firstOrNull { it.first == key }?.second
    open fun getBooleanQueryParameter(key: String, defaultValue: Boolean): Boolean =
        getQueryParameter(key)?.lowercase()?.let { it != "false" && it != "0" } ?: defaultValue

    open fun buildUpon(): Builder = Builder().also { b ->
        getScheme()?.let { b.scheme(it) }; getEncodedAuthority()?.let { b.encodedAuthority(it) }
        getEncodedPath()?.let { b.encodedPath(it) }; getEncodedQuery()?.let { b.encodedQuery(it) }; getEncodedFragment()?.let { b.encodedFragment(it) }
    }

    override fun toString(): String = text
    override fun equals(other: Any?) = other is Uri && other.text == text
    override fun hashCode() = text.hashCode()

    class Builder {
        private var scheme: String? = null
        private var authority: String? = null
        private var path = ""
        private var query: String? = null
        private var fragment: String? = null

        fun scheme(s: String?) = apply { scheme = s }
        fun authority(a: String?) = apply { authority = a }
        fun encodedAuthority(a: String?) = apply { authority = a }
        fun path(p: String?) = apply { path = encode(p ?: "", "/") }
        fun encodedPath(p: String?) = apply { path = p ?: "" }
        fun appendPath(segment: String) = apply { path = path.trimEnd('/') + "/" + encode(segment, "") }
        fun appendEncodedPath(segment: String) = apply { path = path.trimEnd('/') + "/" + segment.trimStart('/') }
        fun query(q: String?) = apply { query = q?.let { encode(it, "=&") } }
        fun encodedQuery(q: String?) = apply { query = q }
        fun clearQuery() = apply { query = null }
        fun appendQueryParameter(key: String, value: String?) = apply {
            query = (query?.let { "$it&" } ?: "") + encode(key, "") + "=" + encode(value ?: "", "")
        }
        fun fragment(f: String?) = apply { fragment = f?.let { encode(it, "") } }
        fun encodedFragment(f: String?) = apply { fragment = f }

        fun build(): Uri = parse(buildString {
            scheme?.let { append(it).append(':') }
            authority?.let { append("//").append(it) }
            append(path)
            query?.let { append('?').append(it) }
            fragment?.let { append('#').append(it) }
        })
    }

    companion object {
        private val PATTERN = Regex("^(([^:/?#]+):)?(//([^/?#]*))?([^?#]*)(\\?([^#]*))?(#(.*))?$", RegexOption.DOT_MATCHES_ALL)
        @JvmField val EMPTY: Uri = Uri("")

        @JvmStatic fun parse(uriString: String): Uri = Uri(uriString)

        @JvmStatic fun encode(s: String): String = encode(s, null)

        /** Percent-encodes everything except letters, digits, "_-!.~'()*" and any characters in [allow]. */
        @JvmStatic fun encode(s: String, allow: String?): String = buildString {
            for (b in s.toByteArray(Charsets.UTF_8)) {
                val c = (b.toInt() and 0xFF).toChar()
                if (c.isLetterOrDigit() && b >= 0 || c in "_-!.~'()*" || (allow != null && c in allow)) append(c) else append('%').append("%02X".format(b.toInt() and 0xFF))
            }
        }

        @JvmStatic fun decode(s: String?): String? = s?.let { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }
        private fun dec(s: String): String = URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")

        @JvmStatic fun withAppendedPath(base: Uri, pathSegment: String): Uri = base.buildUpon().appendEncodedPath(pathSegment).build()
    }
}

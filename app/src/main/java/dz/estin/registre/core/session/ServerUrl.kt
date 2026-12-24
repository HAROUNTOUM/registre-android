package dz.estin.registre.core.session

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object ServerUrl {
    /** Origin of what the user typed ("https://host[:port]"), or null when unusable. */
    fun normalize(input: String, allowHttp: Boolean): String? {
        val text = input.trim()
        if (text.isEmpty() || text.any(Char::isWhitespace)) return null
        val url = (if ("://" in text) text else "https://$text").toHttpUrlOrNull() ?: return null
        if (!url.isHttps && !allowHttp) return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        return url.newBuilder().encodedPath("/").query(null).fragment(null).build().toString().trimEnd('/')
    }
}

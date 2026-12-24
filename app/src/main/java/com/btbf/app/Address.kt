package com.btbf.app

import java.net.URLEncoder

/** Macht aus einer Eingabe eine URL oder, wenn es keine Adresse ist, eine Websuche. */
object Address {
    private val host = Regex("""^(localhost|[\p{L}\d-]+(\.[\p{L}\d-]+)+)(:\d+)?([/?#].*)?$""")

    fun toUrl(input: String): String? {
        val text = input.trim()
        return when {
            text.isEmpty() -> null
            text.startsWith("http://", true) || text.startsWith("https://", true) -> text
            host.matches(text) -> "https://$text"
            else -> "https://duckduckgo.com/?q=" + URLEncoder.encode(text, "UTF-8")
        }
    }
}

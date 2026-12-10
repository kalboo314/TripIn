package com.njxzu.tripin.core.agent

/**
 * Strips markdown fences and returns the first complete, balanced JSON object,
 * ignoring any prose the model adds before or after it.
 */
fun extractJsonObject(raw: String): String {
    val text = raw.trim().replace("```json", "").replace("```", "")
    val start = text.indexOf('{')
    if (start < 0) return text

    var depth = 0
    var inString = false
    var escaped = false
    for (i in start until text.length) {
        val ch = text[i]
        if (inString) {
            when {
                escaped -> escaped = false
                ch == '\\' -> escaped = true
                ch == '"' -> inString = false
            }
        } else {
            when (ch) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(start, i + 1)
                }
            }
        }
    }
    return text.substring(start)
}

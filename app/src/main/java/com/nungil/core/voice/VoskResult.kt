package com.nungil.core.voice

import org.json.JSONObject

/** Reads what the Vosk recognizer answers (JSON text). A sound that is no word ("[unk]") is left out. */
object VoskResult {
    /** The guesses of `{"alternatives": [{"confidence": 1.0, "text": "jonli skaner"}]}` or `{"text": "…"}`, the best first. */
    fun guesses(json: String): List<String> {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val all = o.optJSONArray("alternatives")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).optString("text") } }
            ?: listOf(o.optString("text"))
        return all.map(::clean).filter { it.isNotEmpty() }.distinct()
    }

    /** The words of `{"partial": "jonli"}`, or "". */
    fun partial(json: String): String = runCatching { clean(JSONObject(json).optString("partial")) }.getOrDefault("")

    private fun clean(text: String): String = text.replace("[unk]", " ").replace("<unk>", " ").trim().replace(Regex("\\s+"), " ")
}

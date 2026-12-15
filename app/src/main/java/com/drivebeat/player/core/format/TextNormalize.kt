package com.drivebeat.player.core.format

import java.text.Normalizer

private val Marks = Regex("\\p{Mn}+")

/** Lower-case, accent-free form so typing "bua yeu" finds "Bùa Yêu". */
fun searchKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Marks, "")
        .replace('đ', 'd').replace('Đ', 'D')
        .lowercase()

/**
 * Returns null for missing or undecodable tag text: "<unknown>", or text holding replacement /
 * private-use characters, which is what wrongly encoded ID3 tags turn into.
 */
fun cleanTag(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty() || text.equals("<unknown>", ignoreCase = true)) return null
    if (text.any { it == '�' || it in ''..'' || (it.isISOControl()) }) return null
    return text
}

private const val VIETNAMESE_LETTERS = "àáâãèéêìíòóôõùúýăđĩũơư"

/** True when [text] has letters outside ASCII and Vietnamese, a hint that its encoding was guessed wrong. */
fun looksMisdecoded(text: String): Boolean = text.any {
    it.code > 0x7F && it.isLetter() && it.lowercaseChar() !in VIETNAMESE_LETTERS && it !in '\u1EA0'..'\u1EF9'
}

/** "Ngam-Hoa-Le-Roi.mp3" -> "Ngam Hoa Le Roi". Used when a file has no usable title tag. */
fun titleFromFileName(fileName: String): String =
    fileName.substringBeforeLast('.').replace(Regex("[-_]+"), " ").trim().ifEmpty { fileName }

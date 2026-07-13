package com.mostafanema.wahaoa.data.parser

internal fun String.elementTextById(id: String): String? {
    val escapedId = Regex.escape(id)
    val content = Regex(
        "<([a-zA-Z0-9]+)\\b[^>]*\\bid\\s*=\\s*(['\"])$escapedId\\2[^>]*>(.*?)</\\1>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    ).find(this)?.groupValues?.get(3) ?: return null
    return content.cleanHtmlText().takeIf(String::isNotBlank)
}

internal fun String.attachmentFileNames(): List<String> = Regex(
    "<a\\b[^>]*\\bclass\\s*=\\s*(['\"])[^'\"]*\\battach_name\\b[^'\"]*\\1[^>]*>(.*?)</a>",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
).findAll(this)
    .map { it.groupValues[2].cleanHtmlText() }
    .filter(String::isNotBlank)
    .distinct()
    .toList()

internal fun String.formValueByName(name: String): String {
    val escapedName = Regex.escape(name)
    val inputTag = Regex(
        "<input\\b[^>]*\\bname\\s*=\\s*(['\"])$escapedName\\1[^>]*>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    ).find(this)?.value
    if (inputTag != null) {
        return Regex(
            "\\bvalue\\s*=\\s*(['\"])(.*?)\\1",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        ).find(inputTag)?.groupValues?.get(2).orEmpty().decodeOaHtml()
    }

    return Regex(
        "<textarea\\b[^>]*\\bname\\s*=\\s*(['\"])$escapedName\\1[^>]*>(.*?)</textarea>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    ).find(this)?.groupValues?.get(2).orEmpty().decodeOaHtml()
}

internal fun String.decodeOaHtml(): String = this
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")

private fun String.cleanHtmlText(): String =
    replace(Regex("<[^>]+>"), " ")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()

package com.mostafanema.wahaoa.data.parser

import com.mostafanema.wahaoa.domain.model.SwapApplicationDetails
import kotlinx.datetime.LocalDate

internal fun String.oaAttribute(name: String): String? = Regex(
    """(?:^|\s)${Regex.escape(name)}\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
    RegexOption.IGNORE_CASE,
).find(this)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.decodeOaHtml()

internal fun String.swapFormDefaults(): Map<String, String> = Regex(
    """<input\b[^>]*>""", RegexOption.IGNORE_CASE,
).findAll(this).mapNotNull { match ->
    val tag = match.value
    if (tag.oaAttribute("type")?.lowercase() != "hidden") return@mapNotNull null
    val name = tag.oaAttribute("name") ?: return@mapNotNull null
    name to tag.oaAttribute("value").orEmpty()
}.toMap()

internal fun String.swapField(name: String): String = Regex(
    """<input\b[^>]*>""", RegexOption.IGNORE_CASE,
).findAll(this).firstOrNull { it.value.oaAttribute("name") == name }
    ?.value?.oaAttribute("value") ?: formValueByName(name)

internal fun parseSwapDetails(html: String): SwapApplicationDetails {
    fun date(name: String) = runCatching { LocalDate.parse(html.swapField(name).replace('/', '-')) }.getOrNull()
    return SwapApplicationDetails(
        workStart = date("DATA_6"), workEnd = date("DATA_7"),
        restStart = date("DATA_8"), restEnd = date("DATA_9"),
        swappedDays = html.swapField("DATA_10").toIntOrNull(), location = html.swapField("DATA_11"),
        reason = html.swapField("DATA_12"), assignment = html.swapField("DATA_13"),
    )
}

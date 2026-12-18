package com.bhavyakorat.ingrediento.ui.settings

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Guards the Hindi and Gujarati translations (res/values-hi, res/values-gu).
 *
 * Why: if a translation loses a "%1$d", the app CRASHES when it shows that text.
 * And a forgotten line silently shows English. This test catches both, with a clear message.
 * Reads the XML files directly (like RecipesJsonValidationTest reads recipes.json).
 */
class StringsTranslationTest {

    private val res = File("src/main/res")
    private val placeholder = Regex("""%\d+\$[sd]""")

    /** name -> list of texts (one for <string>, one per <item> for <plurals>). */
    private fun read(folder: String): Map<String, List<String>> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "$folder/strings.xml"))
        val out = linkedMapOf<String, List<String>>()
        val root = doc.documentElement
        for (i in 0 until root.childNodes.length) {
            val node = root.childNodes.item(i) as? Element ?: continue
            if (node.getAttribute("translatable") == "false") continue
            val texts = when (node.tagName) {
                "string" -> listOf(node.textContent)
                "plurals" -> (0 until node.getElementsByTagName("item").length)
                    .map { node.getElementsByTagName("item").item(it).textContent }
                else -> continue
            }
            out[node.getAttribute("name")] = texts
        }
        return out
    }

    private fun placeholders(texts: List<String>) = texts.flatMap { placeholder.findAll(it).map { m -> m.value } }.toSet()

    private val english = read("values")

    private fun checkLanguage(folder: String) {
        val translated = read(folder)
        val missing = english.keys - translated.keys
        assertTrue("$folder is missing: $missing", missing.isEmpty())
        val extra = translated.keys - english.keys
        assertTrue("$folder has names that English doesn't (typo?): $extra", extra.isEmpty())
        english.forEach { (name, texts) ->
            assertEquals(
                "$folder/$name must keep the same %…\$s / %…\$d as English",
                placeholders(texts), placeholders(translated.getValue(name)),
            )
            assertTrue("$folder/$name is empty", translated.getValue(name).all { it.isNotBlank() })
        }
    }

    @Test fun hindi_is_complete_and_safe() = checkLanguage("values-hi")

    @Test fun gujarati_is_complete_and_safe() = checkLanguage("values-gu")

    /** Settings list, values-XX folders and locales_config.xml must name the same languages. */
    @Test
    fun every_language_is_listed_everywhere() {
        val config = File(res, "xml/locales_config.xml").readText()
        val configTags = Regex("""android:name="([^"]+)"""").findAll(config).map { it.groupValues[1] }.toSet()
        val appTags = AppLanguage.entries.map { it.tag }.toSet()
        assertEquals(appTags, configTags)
        AppLanguage.entries.filter { it != AppLanguage.ENGLISH }.forEach {
            assertTrue("res/values-${it.tag}/strings.xml is missing", File(res, "values-${it.tag}/strings.xml").exists())
        }
    }
}

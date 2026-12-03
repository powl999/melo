/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every shipped language has every English string, with the same placeholders. */
class TranslationsTest {
    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }
    private val languages = listOf("fr", "de", "es", "it", "pt-rBR")
    private val placeholder = Regex("""%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?[sdfxXc%]""")

    /** Each translatable string's placeholders; for plurals, those of the "other" form. */
    private fun strings(dir: String): Map<String, List<String>> {
        val out = HashMap<String, List<String>>()
        File(res, dir).listFiles { f -> f.name.endsWith(".xml") }.orEmpty().forEach { file ->
            val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
            val nodes = root.childNodes
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as? Element ?: continue
                if (e.getAttribute("translatable") == "false") continue
                val text = when (e.tagName) {
                    "string" -> e.textContent
                    "plurals" -> (0 until e.childNodes.length).map { e.childNodes.item(it) }
                        .filterIsInstance<Element>().firstOrNull { it.getAttribute("quantity") == "other" }?.textContent.orEmpty()
                    else -> continue
                }
                out[e.getAttribute("name")] = placeholder.findAll(text).map { it.value }.sorted().toList()
            }
        }
        return out
    }

    @Test fun everyLanguageIsComplete() {
        val english = strings("values")
        for (language in languages) {
            val translated = strings("values-$language")
            val missing = english.keys - translated.keys
            assertTrue("values-$language misses $missing", missing.isEmpty())
        }
    }

    @Test fun placeholdersMatchTheEnglish() {
        val english = strings("values")
        for (language in languages) {
            val wrong = strings("values-$language").filter { (name, found) -> english[name]?.let { it != found } == true }.keys
            assertTrue("values-$language has other placeholders in $wrong", wrong.isEmpty())
        }
    }
}

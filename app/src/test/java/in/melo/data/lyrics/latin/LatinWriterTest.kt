/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Words whose everyday Latin spelling is known. */
class LatinWriterTest {
    private fun check(vararg words: Pair<String, String>, song: String = "") {
        val wrong = words.mapNotNull { (from, expected) ->
            val got = LatinWriter(song.ifEmpty { from }).write(from).text
            if (got == expected) null else "$from: $got, expected $expected"
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun hindi() = check(
        "ज़िंदगी" to "zindagi", "तुझे" to "tujhe", "मैं" to "main", "भूल" to "bhool", "लड़की" to "ladki",
        "मोहब्बत" to "mohabbat", "धड़कन" to "dhadkan", "समझना" to "samajhna", "मतलब" to "matlab",
        "नहीं" to "nahin", "में" to "mein", "प्यार" to "pyaar", "दर्द" to "dard", "सत्य" to "satya",
        "क्या" to "kya", "हुआ" to "hua", "गई" to "gai", "है" to "hai", "न" to "na", "ज्ञान" to "gyaan",
        "अच्छा" to "achha", "करता" to "karta", "फ़िर" to "fir", "फिर" to "phir", "तेरा मेरा।" to "tera mera.",
        "सपने" to "sapne", "आसमान" to "aasmaan", "दिल" to "dil", "हूँ" to "hoon", "नमः" to "namah",
        "चन्द्र" to "chandra", "फ़िक्र" to "fikr", "चाहिए" to "chaahiye", "समय" to "samay", "संभल" to "sambhal",
        "कृष्ण" to "krishna", "मंत्र" to "mantra", "शब्द" to "shabd", "बच्चा" to "baccha", "वह" to "woh",
        "यह" to "yeh", "हम" to "hum", "माँ" to "maa", "दोनों" to "donon", "बातें" to "baatein", "१२" to "12",
    )

    @Test
    fun otherNorthernScripts() = check(
        // Punjabi
        "ਪਿਆਰ" to "piyaar", "ਹੀਰੀਏ" to "heeriye", "ਰਹੀਆਂ" to "rahiyaan", "ਦਿੱਲੀ" to "dilli", "ਅੱਛਾ" to "achha", "ਰੰਗ" to "rang",
        // Gujarati
        "પ્રેમ" to "prem", "ગુજરાત" to "gujraat",
        // Bengali
        "আমি" to "ami", "তোমার" to "tomar", "আমরা" to "amra", "কখনো" to "kokhono", "বলতে" to "bolte",
        "বাংলা" to "bangla", "জন্য" to "jonyo", "মন" to "mon", "হৃদয়" to "hridoy", "ক্ষমা" to "khoma", "স্বপ্ন" to "sopno",
        // Odia
        "ଜଗନ୍ନାଥ" to "jagannaatha",
    )

    @Test
    fun southernScripts() = check(
        // Tamil says one letter hard or soft by where it stands.
        "தமிழ்" to "thamizh", "காதல்" to "kaadhal", "நான்" to "naan", "நீ" to "nee", "அன்பு" to "anbu",
        "பக்கம்" to "pakkam", "நன்றி" to "nandri", "காற்று" to "kaatru", "வந்து" to "vandhu", "தங்கம்" to "thangam",
        "கொஞ்சம்" to "konjam", "அம்மா" to "amma", "முத்து" to "muthu", "அவர்கள்" to "avargal", "ஃபோன்" to "fon", "ஹக்" to "hak",
        // Telugu
        "ప్రేమ" to "prema", "నువ్వు" to "nuvvu", "హృదయం" to "hrudayam", "నిన్ను" to "ninnu",
        // Kannada
        "ಪ್ರೀತಿ" to "preeti", "ನನ್ನ" to "nanna",
        // Malayalam has letters for a consonant with no vowel.
        "ഞാൻ" to "njaan", "എന്റെ" to "ente", "നിന്റെ" to "ninte", "മലയാളം" to "malayaalam", "അവൾ" to "aval",
        "ചിലരുടെ" to "chilarude", "കണ്ടു" to "kandu", "കട്ട" to "katta", "മുത്ത്" to "muth",
    )

    @Test
    fun korean() = check(
        "사랑해" to "saranghae", "감사합니다" to "gamsahamnida", "같이" to "gachi", "좋아" to "joa", "좋고" to "joko",
        "한국어" to "hangugeo", "신라" to "silla", "없어" to "eopseo", "설날" to "seollal", "괜찮아" to "gwaenchana",
        "독립" to "dongnip", "안녕" to "annyeong", "종로" to "jongno", "않고" to "anko", "싫어" to "sireo",
        "읽고" to "ilgo", "해돋이" to "haedoji", "좋네" to "jonne", "영원히 너를" to "yeongwonhi neoreul", "꽃" to "kkot",
    )

    @Test
    fun cyrillic() {
        check(
            "Привет" to "Privet", "Я люблю" to "Ya lyublyu", "моё" to "moyo", "есть" to "yest", "ЛЮБОВЬ" to "LYUBOV",
            "Ещё" to "Yeshchyo", "семья" to "semya", "борщ" to "borshch", "хочу" to "khochu", "объект" to "obyekt", "новый" to "novy", "мой" to "moy",
        )
        // The same letters in the languages that say them otherwise, told apart by the rest of the song.
        check("Україна" to "Ukrayina", "гори" to "hory", "мене" to "mene", song = "Україна, гори, мене")
        check("Љубав" to "Ljubav", "жена" to "žena", "срце" to "srce", song = "Љубав, жена, срце")
        check("съм" to "sam", "нощ" to "nosht", song = "съм в тази нощ")
        check("жүрек" to "zhurek", "қазақ" to "qazaq", song = "жүрек қазақ")
    }

    @Test
    fun greek() = check(
        "αγάπη" to "agapi", "μπορώ" to "boro", "καρδιά" to "kardia", "και" to "ke", "τσάι" to "tsai", "αυτό" to "afto",
        "αύριο" to "avrio", "ουρανός" to "ouranos", "ευχαριστώ" to "efharisto", "πάντα" to "panta", "Θεός" to "Theos",
    )

    @Test
    fun kana() = check(
        "ありがとう" to "arigatou", "さくら" to "sakura", "きっと" to "kitto", "ちょっと" to "chotto", "しゃしん" to "shashin",
        "こんにちは" to "konnichiwa", "コーヒー" to "koohii", "マッチ" to "matchi", "きょう" to "kyou", "ほんや" to "hon'ya",
        "ファン" to "fan", "パーティー" to "paatii", "チェック" to "chekku", "ｶﾞｸ" to "gaku", "きみ は" to "kimi wa",
    )

    @Test
    fun leavesTheRestAlone() = check(
        "hello" to "hello", "Tera ज़िक्र" to "Tera zikr", "君の" to "君の", "愛してる baby" to "愛してる baby",
        "我爱你" to "我爱你", "کہ جب" to "کہ جب", "حبيبي" to "حبيبي", "שלום" to "שלום", "" to "", "♪" to "♪",
        "사랑해 baby (oh)" to "saranghae baby (oh)",
    )

    @Test
    fun readsLettersWrittenInParts() {
        val composed = "Привет, мой ёлка"
        val parts = java.text.Normalizer.normalize(composed, java.text.Normalizer.Form.NFD)
        assertEquals(LatinWriter(composed).write(composed).text, LatinWriter(parts).write(parts).text)
    }

    @Test
    fun oddInputNeverFails() {
        // Marks with nothing to stand on, cut-off words, every letter of each block in a row.
        listOf("्", "ा", "़", "ः", "ੱ", "अ्", "क्", "ー", "っ", "ﾞ", "ஃ", "ஃப", "்்", "क्‍", "ं", "ॐ").forEach { LatinWriter(it).write(it) }
        val all = (0x370..0x52F).plus(0x900..0xD7F).plus(0x3040..0x30FF).plus(0xFF66..0xFF9F).map { it.toChar() }
        for (window in all.windowed(3)) for (text in listOf(window, window.reversed())) {
            val line = text.joinToString("")
            val latin = LatinWriter(line).write(line)
            assertEquals(latin.text, latin.source.indices.joinToString("") { latin.slice(it, it + 1) })
        }
        assertFalse(LatinWriter("").write("plain").isChanged)
    }
}

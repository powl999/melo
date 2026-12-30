/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import android.icu.text.Transliterator
import android.os.Build
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/** The Mandarin sound of one Chinese character, without its tone; null when it is not known. */
internal fun interface HanSounds {
    fun of(character: Char): String?

    companion object {
        /** Android's own table, which it has had since version 10. */
        val system: HanSounds? by lazy {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@lazy null
            val table = runCatching { Transliterator.getInstance("Han-Latin") }.getOrNull() ?: return@lazy null
            val known = ConcurrentHashMap<Char, String>()
            HanSounds { c ->
                known.getOrPut(c) { withoutTone(synchronized(table) { table.transliterate(c.toString()) }) }
                    .takeIf { it.isNotEmpty() && it != c.toString() }
            }
        }

        private val tones = Regex("[\u0300-\u0307\u0309-\u036F]")

        /** The dots of "nü" are part of the sound; every other mark is the tone. */
        internal fun withoutTone(pinyin: String): String =
            Normalizer.normalize(Normalizer.normalize(pinyin, Normalizer.Form.NFD).replace(tones, ""), Normalizer.Form.NFC).trim()
    }
}

/** Chinese in pinyin as people type it, a syllable for each character: "yue liang". */
internal object ChineseLatin {
    /** Characters whose sound in songs is not the one the table gives. */
    private val usual = mapOf(
        '得' to "de", '著' to "zhe", '妳' to "ni", '嗯' to "en", '长' to "chang", '長' to "chang", '弹' to "tan", '彈' to "tan",
    )

    /** Words that say a character another way, longest first where they share a start. */
    private val words: Map<Char, List<Pair<String, List<String>>>> = listOf(
        "音乐 yin yue", "音樂 yin yue", "乐队 yue dui", "樂隊 yue dui", "乐曲 yue qu", "樂曲 yue qu", "乐章 yue zhang", "樂章 yue zhang",
        "睡觉 shui jiao", "睡覺 shui jiao", "睡着 shui zhao", "睡著 shui zhao", "一觉 yi jiao", "一覺 yi jiao",
        "长大 zhang da", "長大 zhang da", "成长 cheng zhang", "成長 cheng zhang", "生长 sheng zhang", "生長 sheng zhang",
        "长出 zhang chu", "長出 zhang chu", "长满 zhang man", "長滿 zhang man", "长成 zhang cheng", "長成 zhang cheng", "家长 jia zhang", "家長 jia zhang",
        "归还 gui huan", "歸還 gui huan", "还给 huan gei", "還給 huan gei", "偿还 chang huan", "償還 chang huan",
        "了解 liao jie", "不了 bu liao", "得了 de liao", "了结 liao jie", "了結 liao jie", "明了 ming liao",
        "为了 wei le", "為了 wei le", "除了 chu le", "忘了 wang le",
        "着急 zhao ji", "著急 zhao ji", "着火 zhao huo", "著火 zhao huo", "着迷 zhao mi", "著迷 zhao mi", "找不着 zhao bu zhao", "找不著 zhao bu zhao",
        "着落 zhuo luo", "著落 zhuo luo", "执着 zhi zhuo", "執著 zhi zhuo", "沉着 chen zhuo", "沉著 chen zhuo", "穿着 chuan zhe",
        "重新 chong xin", "重复 chong fu", "重複 chong fu", "重来 chong lai", "重來 chong lai", "重逢 chong feng", "重演 chong yan", "重叠 chong die", "重疊 chong die",
        "银行 yin hang", "銀行 yin hang", "一行行 yi hang hang", "行间 hang jian", "行間 hang jian",
        "大地 da di", "天地 tian di", "土地 tu di", "地方 di fang", "地球 di qiu", "地图 di tu", "地圖 di tu", "地上 di shang", "地下 di xia", "地铁 di tie", "地鐵 di tie",
        "地址 di zhi", "地平线 di ping xian", "地平線 di ping xian", "地狱 di yu", "地獄 di yu", "地点 di dian", "地點 di dian", "原地 yuan di", "心地 xin di", "境地 jing di", "落地 luo di", "满地 man di", "滿地 man di", "目的地 mu di di", "目的 mu di", "草地 cao di", "雪地 xue di", "遍地 bian di", "陆地 lu di", "陸地 lu di",
        "淹没 yan mo", "淹沒 yan mo", "沉没 chen mo", "沉沒 chen mo", "埋没 mai mo", "埋沒 mai mo", "吞没 tun mo", "吞沒 tun mo", "出没 chu mo", "出沒 chu mo",
        "西藏 xi zang", "宝藏 bao zang", "寶藏 bao zang", "朝阳 zhao yang", "朝陽 zhao yang", "朝夕 zhao xi", "今朝 jin zhao", "朝朝暮暮 zhao zhao mu mu",
        "投降 tou xiang", "调整 tiao zheng", "調整 tiao zheng", "调皮 tiao pi", "調皮 tiao pi", "空调 kong tiao", "空調 kong tiao", "子弹 zi dan", "子彈 zi dan", "炸弹 zha dan", "炸彈 zha dan",
        "似的 shi de", "便宜 pian yi", "传记 zhuan ji", "傳記 zhuan ji", "可恶 ke wu", "可惡 ke wu", "厌恶 yan wu", "厭惡 yan wu",
        "头发 tou fa", "分量 fen liang", "暖和 nuan huo", "角色 jue se", "给予 ji yu", "給予 ji yu", "曲折 qu zhe", "宿命 su ming", "星宿 xing xiu",
        "模样 mu yang", "模樣 mu yang", "参差 cen ci", "參差 cen ci", "人参 ren shen", "人參 ren shen", "因为 yin wei", "什么 shen me", "甚么 shen me", "甚麼 shen me",
        "称心 chen xin", "稱心 chen xin", "单于 chan yu", "倾倒 qing dao", "说服 shuo fu", "會計 kuai ji", "会计 kuai ji", "爱好 ai hao", "尽管 jin guan",
        "率领 shuai ling", "效率 xiao lü", "旋律 xuan lü", "奇数 ji shu", "数不清 shu bu qing", "角落 jiao luo", "寂寞 ji mo", "薄荷 bo he", "刹那 cha na", "剎那 cha na",
    ).map { entry ->
        val parts = entry.split(' ')
        parts[0] to parts.drop(1)
    }.onEach { (word, sounds) -> check(word.length == sounds.size) { word } }
        .groupBy { it.first.first() }.mapValues { (_, list) -> list.sortedByDescending { it.first.length } }

    fun write(source: String, from: Int, to: Int, sounds: HanSounds, out: LatinBuilder) {
        var at = from
        while (at < to) {
            val word = words[source[at]]?.firstOrNull { (text, _) -> source.startsWith(text, at) && at + text.length <= to }
            for (sound in word?.second ?: listOf(usual[source[at]] ?: sounds.of(source[at]) ?: source[at].toString())) {
                out.putWord(at, at + 1, sound)
                at++
            }
        }
    }
}

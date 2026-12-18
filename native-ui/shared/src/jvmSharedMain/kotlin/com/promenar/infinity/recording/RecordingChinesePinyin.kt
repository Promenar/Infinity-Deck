package com.promenar.infinity.recording

import java.io.DataInputStream

/** Android 与桌面录音共用的离线无声调拼音表。 */
internal object RecordingChinesePinyin {
    private const val FIRST_HAN = 0x4E00
    private const val RANGE_COUNT = 20992

    private val table: Array<List<String>> by lazy {
        val base = runCatching {
            RecordingChinesePinyin::class.java.classLoader
                ?.getResourceAsStream("recording/hanzi_pinyin_v1.bin")
                ?.let { stream ->
                    DataInputStream(stream.buffered()).use { input ->
                        require(input.readInt() == 0x48503031) // HP01
                        val count = input.readUnsignedShort()
                        require(count > 0)
                        val vocabulary = List(count + 1) { index ->
                            if (index == 0) emptyList() else {
                                val bytes = ByteArray(input.readUnsignedByte())
                                input.readFully(bytes)
                                val syllable = bytes.toString(Charsets.UTF_8)
                                require(syllable.isNotEmpty() && syllable.all { it in 'a'..'z' })
                                listOf(syllable)
                            }
                        }
                        require(input.readUnsignedShort() == RANGE_COUNT)
                        Array(RANGE_COUNT) { vocabulary[input.readUnsignedShort()] }.also {
                            require(input.read() == -1)
                        }
                    }
                }
        }.getOrNull() ?: Array<List<String>>(RANGE_COUNT) { emptyList() }

        // 保留字库主读音，同时补齐常见多音字的其他标准读音。
        for ((char, readings) in additionalReadings) {
            val index = char.code - FIRST_HAN
            base[index] = (base[index] + readings.split(' ')).distinct()
        }
        base
    }

    private val fuzzyTable: Array<List<String>> by lazy {
        val normalized = mutableMapOf<List<String>, List<String>>()
        Array(RANGE_COUNT) { index ->
            val readings = table[index]
            normalized.getOrPut(readings) { readings.map(::fuzzyPinyin).distinct() }
        }
    }

    fun readings(char: Char): List<String> {
        val index = char.code - FIRST_HAN
        return if (index in 0 until RANGE_COUNT) table[index] else emptyList()
    }

    fun fuzzyReadings(char: Char): List<String> {
        val index = char.code - FIRST_HAN
        return if (index in 0 until RANGE_COUNT) fuzzyTable[index] else emptyList()
    }

    fun fuzzyPinyin(syllable: String): String {
        val initial = when {
            syllable.startsWith("zh") || syllable.startsWith("ch") || syllable.startsWith("sh") ->
                syllable.removeRange(1, 2)
            syllable.startsWith("l") -> "n" + syllable.substring(1)
            else -> syllable
        }
        return when {
            initial.endsWith("eng") || initial.endsWith("ing") || initial.endsWith("ang") ->
                initial.dropLast(1)
            else -> initial
        }
    }

    private val additionalReadings = mapOf(
        '地' to "di de", '得' to "de dei", '长' to "chang zhang", '重' to "zhong chong",
        '行' to "xing hang", '朝' to "chao zhao", '乐' to "le yue", '厦' to "sha xia",
        '单' to "dan shan", '曾' to "zeng ceng", '贾' to "jia gu", '区' to "qu ou",
        '解' to "jie xie", '仇' to "chou qiu", '盛' to "sheng cheng", '传' to "chuan zhuan",
        '调' to "tiao diao", '和' to "he huo", '率' to "lv shuai", '校' to "xiao jiao",
        '藏' to "cang zang", '角' to "jiao jue", '泊' to "bo po", '核' to "he hu",
        '模' to "mo mu", '奇' to "qi ji", '强' to "qiang jiang", '参' to "can shen",
        '差' to "cha chai", '省' to "sheng xing", '宿' to "su xiu", '系' to "xi ji",
        '血' to "xue xie", '弹' to "tan dan", '柏' to "bai bo", '查' to "cha zha",
        '大' to "da dai", '石' to "shi dan", '绿' to "lv lu", '塞' to "sai se",
        '拓' to "tuo ta", '蔚' to "wei yu", '翟' to "zhai di", '折' to "zhe she",
        '艾' to "ai yi", '阿' to "a e", '蚌' to "bang beng", '堡' to "bao bu pu",
        '秘' to "mi bi", '便' to "bian pian", '薄' to "bo bao", '禅' to "chan shan",
        '澄' to "cheng deng", '恶' to "e wu", '番' to "fan pan", '佛' to "fo fu",
        '盖' to "gai ge", '给' to "gei ji", '龟' to "gui jun qiu", '降' to "jiang xiang",
        '劲' to "jin jing", '颈' to "jing geng", '壳' to "ke qiao", '露' to "lu lou",
        '落' to "luo la lao", '陆' to "lu liu", '脉' to "mai mo", '埋' to "mai man",
        '蔓' to "man wan", '抹' to "mo ma", '哪' to "na ne", '弄' to "nong long",
        '胖' to "pang pan", '炮' to "pao bao", '屏' to "ping bing", '曝' to "pu bao",
        '栖' to "qi xi", '卡' to "ka qia", '圈' to "quan juan", '雀' to "que qiao",
        '色' to "se shai", '杉' to "shan sha", '什' to "shen shi", '似' to "si shi",
        '说' to "shuo shui", '汤' to "tang shang", '尾' to "wei yi", '纤' to "xian qian",
        '削' to "xiao xue", '咽' to "yan ye", '择' to "ze zhai", '扎' to "zha za",
        '轧' to "zha ya", '粘' to "zhan nian", '着' to "zhe zhuo zhao", '幢' to "zhuang chuang",
        '都' to "dou du", '还' to "hai huan", '会' to "hui kuai", '了' to "le liao",
        '没' to "mei mo", '觉' to "jue jiao", '提' to "ti di", '华' to "hua",
        '任' to "ren", '数' to "shu", '处' to "chu", '为' to "wei",
    )
}

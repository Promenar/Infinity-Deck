package com.promenar.infinity.recording

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Locale
import java.util.UUID

@Serializable
internal data class RecordingHotword(val id: String, val text: String, val spoken: String = "", val enabled: Boolean = true)

internal data class RecordingHotwordImport(val added: Int, val existing: Int, val invalid: Int)

internal object RecordingHotwordPolicy {
    const val MAX_LIBRARY = 1000
    const val MAX_SESSION = 50
    const val MAX_LENGTH = 50
    private val json = Json { encodeDefaults = true }

    fun normalize(entry: RecordingHotword): RecordingHotword {
        val result = entry.copy(text = entry.text.trim(), spoken = entry.spoken.trim())
        require(result.id.isNotBlank() && result.id.length <= 100 && result.id.none(Char::isISOControl))
        require(result.text.isNotBlank() && result.text.length <= MAX_LENGTH && result.spoken.length <= MAX_LENGTH)
        return result
    }

    fun validate(entries: List<RecordingHotword>): List<RecordingHotword> {
        require(entries.size <= MAX_LIBRARY)
        val clean = entries.map(::normalize)
        require(clean.map { it.id }.distinct().size == clean.size)
        require(clean.map { it.text.lowercase(Locale.ROOT) }.distinct().size == clean.size)
        return clean
    }

    fun encode(entries: List<RecordingHotword>): String = json.encodeToString(validate(entries))
    fun decode(text: String): List<RecordingHotword> = validate(json.decodeFromString<List<RecordingHotword>>(text))

    fun sessionWords(words: List<String>): List<String> = words.map(String::trim).filter(String::isNotBlank)
        .distinctBy { it.lowercase(Locale.ROOT) }.also {
            require(it.size <= MAX_SESSION && it.all { word -> word.length <= MAX_LENGTH })
        }

    fun splitSession(text: String): List<String> = text.split(Regex("[、,，\\r\\n]+"))
        .map(String::trim).filter(String::isNotBlank).distinctBy { it.lowercase(Locale.ROOT) }
        .map { it.take(MAX_LENGTH) }.take(MAX_SESSION)

    fun import(text: String, entries: List<RecordingHotword>): Pair<List<RecordingHotword>, RecordingHotwordImport> {
        val (fresh, result) = planImport(text, entries)
        return (entries + fresh.map { it.copy(id = UUID.randomUUID().toString()) }) to result
    }

    fun previewImport(text: String, entries: List<RecordingHotword>): RecordingHotwordImport =
        planImport(text, entries).second

    private fun planImport(text: String, entries: List<RecordingHotword>): Pair<List<RecordingHotword>, RecordingHotwordImport> {
        val fresh = mutableListOf<RecordingHotword>()
        val names = entries.mapTo(mutableSetOf()) { it.text.lowercase(Locale.ROOT) }
        var existing = 0
        var invalid = 0
        val lines = text.removePrefix("\uFEFF").lineSequence().map(String::trim)
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("//") }
            .flatMap { line ->
                if ('=' in line || '＝' in line) sequenceOf(line)
                else line.splitToSequence('、', '，', ',', '；', ';').map(String::trim).filter(String::isNotBlank)
            }
        for (line in lines) {
            val pieces = line.split('=', '＝', limit = 3)
            val entry = runCatching {
                require(pieces.size <= 2)
                normalize(RecordingHotword("import", pieces[0], pieces.getOrElse(1) { "" }))
            }.getOrNull()
            when {
                entry == null -> invalid++
                entry.text.lowercase(Locale.ROOT) in names -> existing++
                entries.size + fresh.size >= MAX_LIBRARY -> invalid++
                else -> {
                    fresh.add(entry)
                    names.add(entry.text.lowercase(Locale.ROOT))
                }
            }
        }
        return fresh to RecordingHotwordImport(fresh.size, existing, invalid)
    }
}

/** 文件是热词资料的唯一持久化来源；备份适配器也通过同一原子入口恢复。 */
internal class RecordingHotwordStore(private val file: File) {
    fun read(): List<RecordingHotword> = synchronized(fileLock) {
        if (!file.exists()) emptyList() else {
            require(file.length() <= MAX_FILE_BYTES)
            RecordingHotwordPolicy.decode(file.readText())
        }
    }

    fun delete() = synchronized(fileLock) { check(!file.exists() || file.delete()) }

    fun write(entries: List<RecordingHotword>) = synchronized(fileLock) {
        val bytes = RecordingHotwordPolicy.encode(entries).toByteArray()
        check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs())
        val temporary = File(file.parentFile, "${file.name}.new")
        try {
            temporary.outputStream().use { output -> output.write(bytes); output.fd.sync() }
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            Unit
        } finally { temporary.delete() }
    }

    companion object {
        const val FILE_NAME = "recording-hotwords.json"
        const val MAX_FILE_BYTES = 2L * 1024 * 1024
        private val fileLock = Any()
    }
}

internal fun effectiveRecordingHotwords(session: RecordingSession, library: List<RecordingHotword>): List<RecordingHotword> {
    val enabled = if (session.useHotwordLibrary) library.filter { it.enabled } else emptyList()
    val byText = enabled.associateBy { it.text.lowercase(Locale.ROOT) }
    val local = session.hotwords.mapIndexed { index, word ->
        // 本录音的同名词保留热词库已配置的读法，写法采用本录音的大小写。
        byText[word.lowercase(Locale.ROOT)]?.copy(id = "session-$index", text = word)
            ?: RecordingHotword("session-$index", word)
    }
    return (local + enabled).distinctBy { it.text.lowercase(Locale.ROOT) }
}

internal fun recordingHotwordGlossary(entries: List<RecordingHotword>): String = entries.joinToString("、") { it.text }.take(400)

internal fun recordingTokenCharacters(lines: Sequence<String>): Set<Char> = lines.flatMap { line ->
    line.trim().split(Regex("\\s+"), limit = 2).first().removePrefix("▁").asSequence()
}.filter { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN }.toSet()

internal fun unknownRecordingCharacters(text: String, vocabulary: Set<Char>): List<Char> =
    text.filter { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN && it !in vocabulary }.toList().distinct()

private fun cjk(char: Char): Boolean = when (Character.UnicodeScript.of(char.code)) {
    Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA, Character.UnicodeScript.HANGUL -> true
    else -> false
}

internal enum class RecordingTokenizerKind { BPE_CJK_SPACED, BBPE_RAW, CHAR }

internal interface RecordingHotwordFormatter {
    fun format(
        entries: List<RecordingHotword>,
        vocabulary: Set<Char>,
        tokenizerKind: RecordingTokenizerKind = RecordingTokenizerKind.BPE_CJK_SPACED,
    ): List<String>
}

internal object DefaultRecordingHotwordFormatter : RecordingHotwordFormatter {
    override fun format(
        entries: List<RecordingHotword>,
        vocabulary: Set<Char>,
        tokenizerKind: RecordingTokenizerKind,
    ): List<String> = entries.mapNotNull { entry ->
        val word = entry.spoken.ifBlank { entry.text }.replace(Regex("[/\\r\\n]"), " ")
        if (unknownRecordingCharacters(word + entry.text, vocabulary).isNotEmpty()) return@mapNotNull null
        val formatted = when (tokenizerKind) {
            RecordingTokenizerKind.BPE_CJK_SPACED -> buildString {
                word.forEach { char ->
                    if (cjk(char)) append(' ').append(char).append(' ') else append(char)
                }
            }.replace(Regex("\\s+"), " ").trim()
            RecordingTokenizerKind.BBPE_RAW -> word.replace(Regex("[\\s\\p{Z}]+"), " ").trim()
            RecordingTokenizerKind.CHAR -> word.asSequence().filterNot(Char::isWhitespace).joinToString(" ")
        }
        formatted.takeIf(String::isNotBlank)
    }.distinct()
}

internal fun recordingRecognizerHotwords(entries: List<RecordingHotword>, vocabulary: Set<Char>): List<String> =
    DefaultRecordingHotwordFormatter.format(entries, vocabulary, RecordingTokenizerKind.BPE_CJK_SPACED)

/** 两阶段均在原始转写上匹配，已占用的区间不会再被改写。 */
internal class RecordingHotwordReplacer(entries: List<RecordingHotword>) {
    private val enabled = entries.filter { it.enabled }
    private val replacements = enabled.filter { it.spoken.isNotBlank() && it.spoken != it.text }
        .sortedByDescending { it.spoken.replace(Regex("\\s+"), "").length }
    private val regex = replacements.takeIf { it.isNotEmpty() }?.joinToString("|") { "(${recordingWordPattern(it.spoken.trim(), flexibleSpaces = true)})" }
        ?.let { Regex(it, RegexOption.IGNORE_CASE) }

    private val writtenByFirst = enabled.map { it.text }.filter(String::isNotEmpty)
        .groupBy { it.first() }
    private val homophones = enabled.mapIndexedNotNull { order, entry ->
        val letters = entry.text.filterNot(Char::isWhitespace)
        val hanCount = letters.count { it in '\u4E00'..'\u9FFF' }
        if (hanCount < 2 || letters.any { !recordingLatin(it) && it !in '\u4E00'..'\u9FFF' } ||
            (hanCount == letters.length && letters != entry.text)
        ) null else HomophoneWord(entry.text, letters, order)
    }
    private val exactIndex = HomophoneIndex(homophones, fuzzy = false)
    private val fuzzyIndex = HomophoneIndex(homophones.filter { it.allowFuzzy }, fuzzy = true)
    private val maxHomophoneLength = homophones.maxOfOrNull { it.letters.length } ?: 0

    private data class Edit(val end: Int, val written: String)

    fun replace(text: String): String {
        if (text.isEmpty() || (regex == null && homophones.isEmpty())) return text
        val locked = BooleanArray(text.length)
        val edits = arrayOfNulls<Edit>(text.length)

        // 显式读法优先，沿用原有最长读法、弹性空白和拉丁词边界规则。
        regex?.findAll(text)?.forEach { match ->
            val start = match.range.first
            val end = match.range.last + 1
            val written = replacements[match.groups.drop(1).indexOfFirst { it != null }].text
            edits[start] = Edit(end, written)
            locked.fill(true, start, end)
        }

        if (homophones.isNotEmpty()) {
            val matches = mutableListOf<HomophoneMatch>()
            val exactSeen = IntArray(enabled.size)
            val fuzzySeen = IntArray(enabled.size)
            val bestByLength = arrayOfNulls<HomophoneMatch>(maxHomophoneLength + 1)
            for (start in text.indices) {
                if (locked[start]) continue
                // 正确写法按自身长度参与最长优先竞争：等长时保护原热词不被同音词覆盖，更长的同音热词仍可胜出。
                for (written in writtenByFirst[text[start]].orEmpty()) {
                    val end = start + written.length
                    if (end <= text.length &&
                        text.startsWith(written, start) &&
                        recordingLatinBoundaries(text, start, end, written) &&
                        (start until end).none { locked[it] }
                    ) {
                        matches.add(HomophoneMatch(HomophoneWord(written, written.filterNot(Char::isWhitespace), -1), start, end, fuzzy = false, exactWritten = true))
                    }
                }
                exactIndex.collect(text, start, locked, exactSeen, bestByLength)
                fuzzyIndex.collect(text, start, locked, fuzzySeen, bestByLength)
                for (length in 2..maxHomophoneLength) {
                    val match = bestByLength[length] ?: continue
                    matches.add(match)
                    bestByLength[length] = null
                }
            }
            // 全段最长词优先；同长度时先保护正确原文写法，再选精确同音、原文位置和词库顺序消歧。
            matches.sortWith(compareByDescending<HomophoneMatch> { it.word.letters.length }
                .thenByDescending { it.exactWritten }
                .thenBy { it.fuzzy }.thenBy { it.start }.thenBy { it.word.order })
            for (match in matches) {
                if ((match.start until match.end).any { locked[it] }) continue
                if (!match.exactWritten) {
                    edits[match.start] = Edit(match.end, match.word.written)
                }
                locked.fill(true, match.start, match.end)
            }
        }

        if (edits.all { it == null }) return text
        return buildString(text.length) {
            var index = 0
            while (index < text.length) {
                val edit = edits[index]
                if (edit == null) {
                    append(text[index])
                    index++
                } else {
                    append(edit.written)
                    index = edit.end
                }
            }
        }
    }
}

private data class HomophoneWord(val written: String, val letters: String, val order: Int) {
    private val mixed = letters.any(::recordingLatin)
    val allowFuzzy = !mixed && letters.length >= 3
    // 混合词原有的同类字符间空白予以保留，跨中英文边界的空白可以省略。
    private val spaceBefore = if (written.length == letters.length) null else BooleanArray(letters.length).apply {
        var position = 0
        for (char in written) {
            if (char.isWhitespace()) {
                if (position in indices) this[position] = true
            } else position++
        }
    }

    fun matchEnd(text: String, start: Int, locked: BooleanArray, fuzzy: Boolean): Int? {
        if (text.length - start < letters.length) return null
        var index = start
        for (position in letters.indices) {
            val expected = letters[position]
            val latin = recordingLatin(expected)
            if (mixed && position > 0) {
                val scriptBoundary = recordingLatin(letters[position - 1]) != latin
                val writtenSpace = spaceBefore?.get(position) == true
                if (scriptBoundary || writtenSpace) {
                    val beforeSpace = index
                    while (index < text.length && text[index].isWhitespace()) {
                        if (locked[index]) return null
                        index++
                    }
                    if (!scriptBoundary && index == beforeSpace) return null
                }
            }
            if (index >= text.length || locked[index]) return null
            val actual = text[index]
            if (expected != actual) {
                if (latin) {
                    if (!recordingLatin(actual) || !expected.equals(actual, ignoreCase = true)) return null
                } else {
                    if (recordingLatin(actual)) return null
                    val actualReadings = homophoneKeys(actual, fuzzy)
                    if (!homophoneKeys(expected, fuzzy).any { it in actualReadings }) return null
                }
            }
            index++
        }
        return index.takeIf { recordingLatinBoundaries(text, start, it, letters) }
    }
}

private data class HomophoneMatch(
    val word: HomophoneWord,
    val start: Int,
    val end: Int,
    val fuzzy: Boolean,
    val exactWritten: Boolean = false,
)

/** 按前两个音节建立索引，避免逐字遍历整个热词库或展开所有多音字组合。 */
private class HomophoneIndex(words: List<HomophoneWord>, private val fuzzy: Boolean) {
    private val prefixes = mutableMapOf<String, MutableMap<String, MutableList<HomophoneWord>>>()

    init {
        for (word in words) {
            val firstKeys = homophoneKeys(word.letters[0], fuzzy)
            val secondKeys = homophoneKeys(word.letters[1], fuzzy)
            for (first in firstKeys) {
                val secondIndex = prefixes.getOrPut(first) { mutableMapOf() }
                for (second in secondKeys) {
                    secondIndex.getOrPut(second) { mutableListOf() }.add(word)
                }
            }
        }
    }

    fun collect(
        text: String,
        start: Int,
        locked: BooleanArray,
        seen: IntArray,
        bestByLength: Array<HomophoneMatch?>,
    ) {
        if (prefixes.isEmpty() || start + 1 >= text.length) return
        val firstKeys = homophoneKeys(text[start], fuzzy)
        if (firstKeys.isEmpty()) return
        var next = start + 1
        if (!fuzzy) {
            while (next < text.length && text[next].isWhitespace() && !locked[next]) next++
        }
        if (next >= text.length || locked[next]) return
        val secondKeys = homophoneKeys(text[next], fuzzy)
        for (first in firstKeys) {
            val secondIndex = prefixes[first] ?: continue
            for (second in secondKeys) {
                for (word in secondIndex[second].orEmpty()) {
                    // 多音字可能通过多个索引键命中，同一位置只验证一次该候选。
                    if (seen[word.order] == start + 1) continue
                    seen[word.order] = start + 1
                    val length = word.letters.length
                    // 同一起点与紧凑长度的有效候选消耗相同原文区间，只保留优先命中。
                    val previous = bestByLength[length]
                    if (previous != null) {
                        if (!previous.fuzzy && fuzzy) continue
                        if (previous.fuzzy == fuzzy && previous.word.order <= word.order) continue
                    }
                    val end = word.matchEnd(text, start, locked, fuzzy) ?: continue
                    bestByLength[length] = HomophoneMatch(word, start, end, fuzzy)
                }
            }
        }
    }
}

private fun recordingLatin(char: Char): Boolean =
    char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9'

private fun homophoneKeys(char: Char, fuzzy: Boolean): List<String> = when {
    recordingLatin(char) -> listOf(char.uppercaseChar().toString())
    fuzzy -> RecordingChinesePinyin.fuzzyReadings(char)
    else -> RecordingChinesePinyin.readings(char)
}

private fun recordingLatinBoundaries(text: String, start: Int, end: Int, word: String): Boolean =
    (!recordingLatin(word.first()) || start == 0 || !recordingLatin(text[start - 1])) &&
        (!recordingLatin(word.last()) || end == text.length || !recordingLatin(text[end]))

/** 拉丁词按完整字母数字片段匹配，中文词可出现在连续句子中。 */
private fun recordingWordPattern(word: String, flexibleSpaces: Boolean): String {
    val body = if (flexibleSpaces) word.split(Regex("\\s+")).joinToString("\\s*") { Regex.escape(it) } else Regex.escape(word)
    return (if (recordingLatin(word.first())) "(?<![A-Za-z0-9])" else "") + body +
        (if (recordingLatin(word.last())) "(?![A-Za-z0-9])" else "")
}

internal fun recordingHotwordPattern(entries: List<RecordingHotword>): Regex? {
    val words = entries.map { it.text.trim() }.filter(String::isNotEmpty).sortedByDescending(String::length)
    return words.takeIf(List<String>::isNotEmpty)?.joinToString("|") { recordingWordPattern(it, flexibleSpaces = false) }
        ?.let { Regex(it, RegexOption.IGNORE_CASE) }
}

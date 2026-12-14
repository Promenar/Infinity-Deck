package com.promenar.infinity.data.git

import com.promenar.infinity.desktop.MacCommandResult
import com.promenar.infinity.desktop.MacExecutionPolicy
import com.promenar.infinity.desktop.MacSeatbeltExecutor
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 保留共享检查入口的进程协议，桌面子命令全部由宿主 Git 执行。 */
internal class DesktopGitInspection(
    private val executor: MacSeatbeltExecutor,
    private val cache: File,
) : GitPythonRuntime, GitInspectCommandRunner {
    private val git by lazy {
        val path = System.getenv("PATH").orEmpty().split(File.pathSeparatorChar).map(::File)
        (listOf(File("/usr/bin"), File("/opt/homebrew/bin"), File("/usr/local/bin")) + path.filter(File::isAbsolute))
            .firstNotNullOfOrNull { directory -> File(directory, "git").takeIf { it.isFile && it.canExecute() } }
    }

    override val available: Boolean get() = git != null
    override val launcher: File get() = requireNotNull(git) { "未找到宿主 Git" }
    override fun environment(workspace: File, kind: String): Map<String, String> = emptyMap()

    override suspend fun run(command: GitInspectCommand): GitInspectProcessResult = withContext(Dispatchers.IO) {
        val flag = command.argv.indexOf(GitInspector.FLAG)
        require(flag >= 0)
        val operation = command.argv[flag + 1]
        val options = command.argv.drop(flag + 2).chunked(2).groupBy({ it.first() }, { it[1] })
        val output = File(options.getValue("--output").single())
        val root = command.workingDirectory.canonicalFile
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(command.timeoutSeconds.toLong())
        val inspection = Inspection(root, deadline)
        val encoded = try {
            if (!root.isDirectory ||
                inspection.git("rev-parse", "--is-inside-work-tree", accepted = setOf(0, 1, 128)).stdout.trim() != "true"
            ) {
                """{"version":$VERSION,"repository":false}"""
            } else {
                val limit = options["--limit"]?.single()?.toInt()
                when (operation) {
                    "status" -> wire.encodeToString(inspection.status(entriesLimit(limit)))
                    "read" -> wire.encodeToString(ReadDto(VERSION, true, blobs = options["--blob"].orEmpty().map { inspection.read(it) }))
                    "log" -> wire.encodeToString(inspection.log((limit ?: GitInspectLimits.DEFAULT_COMMITS).coerceIn(0, 500)))
                    "branches" -> wire.encodeToString(inspection.branches(entriesLimit(limit)))
                    "commit" -> wire.encodeToString(inspection.commit(options.getValue("--commit").single(), entriesLimit(limit)))
                    else -> throw InspectFailure("INVALID_ARGUMENT", "未知 Git 检查操作")
                }
            }
        } catch (_: InspectTimeout) {
            return@withContext GitInspectProcessResult(null, true, "")
        } catch (failure: InspectFailure) {
            wire.encodeToString(StatusDto(VERSION, true, InspectErrorDto(failure.code, failure.message)))
        } catch (_: GitUnsafePathException) {
            wire.encodeToString(StatusDto(VERSION, true, InspectErrorDto("UNSAFE_PATH", "文件路径越出工作区")))
        } catch (_: IndexOutOfBoundsException) {
            wire.encodeToString(StatusDto(VERSION, true, InspectErrorDto("INSPECT_FAILED", "宿主 Git 输出格式无效")))
        } catch (_: NoSuchElementException) {
            wire.encodeToString(StatusDto(VERSION, true, InspectErrorDto("INSPECT_FAILED", "宿主 Git 输出不完整")))
        }
        Files.writeString(output.toPath(), encoded)
        GitInspectProcessResult(0, false, "")
    }

    private inner class Inspection(private val root: File, private val deadline: Long) {
        private var diffConfig = emptyList<String>()

        suspend fun git(
            vararg args: String,
            accepted: Set<Int> = setOf(0),
            byteLimit: Int = GitInspector.MAX_OUTPUT_BYTES.toInt(),
            allowTruncated: Boolean = false,
        ): MacCommandResult {
            val remaining = deadline - System.nanoTime()
            if (remaining <= 0) throw InspectTimeout()
            val argv = listOf(launcher.path, "--no-optional-locks", "--no-pager", "--literal-pathspecs",
                "-c", "core.quotepath=false", "-c", "safe.directory=*", "-c", "core.fsmonitor=false",
                "-c", "core.hooksPath=/dev/null", "-c", "core.untrackedCache=false",
                "-c", "i18n.logOutputEncoding=UTF-8", "-c", "log.showSignature=false") + diffConfig + args
            val result = executor.execute(
                argv, root, MacExecutionPolicy.READ_ONLY, cache,
                timeoutMs = TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1),
                maxOutputBytes = byteLimit, inheritEnvironment = false, denyNetwork = true,
                extraEnv = mapOf(
                    "PATH" to "/usr/bin:/bin",
                    "LC_ALL" to "C",
                    "GIT_CONFIG_NOSYSTEM" to "1",
                    "GIT_CONFIG_GLOBAL" to "/dev/null",
                    "GIT_TERMINAL_PROMPT" to "0",
                    "GIT_NO_LAZY_FETCH" to "1",
                ),
            )
            if (result.timedOut) throw InspectTimeout()
            if (result.exitCode !in accepted) throw InspectFailure("INSPECT_FAILED", "宿主 Git 检查失败")
            if (result.stdoutTruncated && !allowTruncated) throw InspectFailure("INSPECT_FAILED", "Git 检查输出超过安全上限")
            return result
        }

        suspend fun status(limit: Int): StatusDto {
            // 工作区差异可能触发仓库登记的外部转换器。只对这次检查禁用这些驱动。
            val keys = git("config", "--null", "--name-only", "--get-regexp", "^filter\\..*\\.(clean|process|required)$",
                accepted = setOf(0, 1)).stdout.nulRecords()
            diffConfig = keys.map { it.substringBeforeLast('.') }.distinct().flatMap { driver ->
                listOf("-c", "$driver.clean=", "-c", "$driver.process=", "-c", "$driver.required=false")
            }
            val porcelain = git("status", "--porcelain=v2", "--branch", "--ahead-behind", "-z",
                "--renames", "--untracked-files=all").stdout.nulRecords().iterator()
            val headers = mutableMapOf<String, String>()
            val staged = mutableListOf<EntryDto>()
            val unstaged = mutableListOf<EntryDto>()
            val untracked = mutableListOf<EntryDto>()
            while (porcelain.hasNext()) {
                val record = porcelain.next()
                when (record.firstOrNull()) {
                    '#' -> record.removePrefix("# ").let { headers[it.substringBefore(' ')] = it.substringAfter(' ') }
                    '?' -> untracked += EntryDto(record.removePrefix("? "), "added")
                    '1', '2', 'u' -> {
                        val fields = record.split(' ', limit = when (record[0]) { '1' -> 9; '2' -> 10; else -> 11 })
                        val path = fields.last()
                        val source = if (record[0] == '2') porcelain.next() else null
                        val xy = fields[1]
                        if (xy[0] != '.') staged += change(path, xy[0], source)
                        if (xy[1] != '.') unstaged += change(path, xy[1], source)
                    }
                }
            }
            val cached = parseDiff(git("diff", "--cached", *DIFF_OPTIONS, "--numstat", "-z", "--").stdout).stats
            val working = parseDiff(git("diff", *DIFF_OPTIONS, "--numstat", "-z", "--").stdout).stats
            val upstream = headers["branch.upstream"]
            val divergence = headers["branch.ab"]?.split(' ')
            val detached = headers["branch.head"] == "(detached)"
            val fetchPath = git("rev-parse", "--git-path", "FETCH_HEAD").stdout.removeSuffix("\n")
            val fetch = File(fetchPath).let { if (it.isAbsolute) it else root.resolve(fetchPath) }
            return StatusDto(
                VERSION, true, branch = headers["branch.head"].takeUnless { detached }, detached = detached,
                head = headers["branch.oid"]?.takeUnless { it == "(initial)" }, unborn = headers["branch.oid"] == "(initial)",
                upstream = upstream,
                ahead = divergence?.getOrNull(0)?.removePrefix("+")?.toIntOrNull(),
                behind = divergence?.getOrNull(1)?.removePrefix("-")?.toIntOrNull(),
                upstreamMissing = upstream?.let { divergence == null },
                lastFetchSeconds = runCatching {
                    Files.getLastModifiedTime(fetch.toPath(), NOFOLLOW_LINKS).to(TimeUnit.SECONDS)
                }.getOrNull(),
                repositoryName = repositoryName(),
                staged = staged.take(limit).withStats(cached), stagedTruncated = staged.size > limit,
                unstaged = unstaged.take(limit).withStats(working), unstagedTruncated = unstaged.size > limit,
                untracked = withUntrackedStats(untracked.take(limit)), untrackedTruncated = untracked.size > limit,
            )
        }

        private fun withUntrackedStats(entries: List<EntryDto>): List<EntryDto> {
            var remaining = 8L * 1024 * 1024
            return entries.mapIndexed { index, entry ->
                if (index >= 128 || remaining <= 0) return@mapIndexed entry.copy(linesSkipped = "budget")
                val file = try {
                    readWorktree(entry.path)
                } catch (_: IOException) {
                    return@mapIndexed entry.copy(linesSkipped = "read_error")
                }
                remaining -= file.size.coerceAtMost(GitInspectLimits.MAX_CONTENT_BYTES.toLong())
                val text = file.text
                if (text != null && !file.symlink) {
                    val lastLine = if (text.isNotEmpty() && !text.endsWith('\n')) 1 else 0
                    entry.copy(addedLines = text.count { it == '\n' } + lastLine, removedLines = 0)
                } else entry.copy(linesSkipped = when {
                    file.binary -> "binary"
                    file.truncated -> "too_large"
                    file.symlink -> "symlink"
                    else -> "read_error"
                })
            }
        }

        private suspend fun repositoryName(): String {
            val remotes = git("remote").stdout.lineSequence().filter(String::isNotBlank).toList()
            val remote = "origin".takeIf { it in remotes } ?: remotes.singleOrNull() ?: return root.name
            val url = git("config", "--null", "--get", "remote.$remote.url", accepted = setOf(0, 1)).stdout.removeSuffix("\u0000")
            val path = if ("://" in url) {
                runCatching { URI(url).takeIf { it.host != null }?.rawPath }.getOrNull()
            } else SCP_REMOTE.matchEntire(url)?.groupValues?.get(1)
            val parts = path?.trim('/')?.split('/')?.takeLast(2)?.toMutableList() ?: return root.name
            if (parts.size != 2) return root.name
            parts[1] = parts[1].removeSuffix(".git")
            return if (parts.all { it != "." && it != ".." && REPOSITORY_SEGMENT.matches(it) }) parts.joinToString("/") else root.name
        }

        private fun readWorktree(path: String): GitFileContent {
            if (System.nanoTime() >= deadline) throw InspectTimeout()
            return WORKTREE_READER.readBlocking(root, path)
        }

        suspend fun read(spec: String): BlobDto {
            val rev = spec.substringBefore(':')
            val path = spec.substringAfter(':', "")
            if (!GitPaths.isSafe(path)) throw GitUnsafePathException(path)
            val absent = BlobDto(rev, path, false)
            if (rev == "WORKTREE") {
                val file = readWorktree(path)
                if (file.exists) return absent.copy(
                    exists = true, mode = if (file.symlink) "120000" else if (Files.isExecutable(root.resolve(path).toPath())) "100755" else "100644",
                    symlink = file.symlink, binary = file.binary, size = file.size,
                    truncated = file.truncated, text = file.text,
                )
                if (!Files.isDirectory(root.resolve(path).toPath(), NOFOLLOW_LINKS)) return absent
            } else if (rev != GitRevisions.INDEX && rev != GitRevisions.HEAD && !GitRevisions.isFullSha(rev.removeSuffix("^"))) {
                throw InspectFailure("INVALID_ARGUMENT", "Git 文件版本无效")
            }
            val indexed = rev == GitRevisions.INDEX || rev == "WORKTREE"
            val entries = if (indexed) {
                git("ls-files", "--stage", "-z", "--", path).stdout.nulRecords()
            } else {
                if (git("rev-parse", "--verify", "$rev^{commit}", accepted = setOf(0, 128)).exitCode != 0) {
                    if (rev == GitRevisions.HEAD || rev.endsWith("^") &&
                        git("rev-parse", "--verify", "${rev.dropLast(1)}^{commit}", accepted = setOf(0, 128)).exitCode == 0) return absent
                    throw InspectFailure("NOT_FOUND", "提交不存在")
                }
                git("ls-tree", "-z", "--full-tree", rev, "--", path).stdout.nulRecords()
            }
            val metadata = entries.filter { it.substringAfter('\t') == path }.map { it.substringBefore('\t').split(' ') }
                .minByOrNull { if (indexed) INDEX_STAGE_PRIORITY.indexOf(it[2]) else 0 } ?: return absent
            val mode = metadata[0]
            val objectId = metadata[if (indexed) 1 else 2]
            if (mode == "160000") {
                val text = "Subproject commit $objectId\n"
                return absent.copy(exists = true, mode = mode, submodule = true, size = text.length.toLong(), text = text)
            }
            if (mode == "040000" || rev == "WORKTREE") return absent
            val size = git("cat-file", "-s", objectId).stdout.trim().toLongOrNull()
                ?: throw InspectFailure("INSPECT_FAILED", "Git 对象大小无效")
            val truncated = size > GitInspectLimits.MAX_CONTENT_BYTES
            val bytes = git("cat-file", "blob", objectId,
                byteLimit = if (truncated) 32 * 1024 else GitInspectLimits.MAX_CONTENT_BYTES,
                allowTruncated = truncated).stdout
            val binary = '\u0000' in (if (truncated) bytes.take(GitInspectLimits.BINARY_SNIFF_BYTES) else bytes)
            return absent.copy(
                exists = true, mode = mode, symlink = mode == "120000", binary = binary, size = size,
                truncated = truncated, text = bytes.takeUnless { binary || truncated },
            )
        }

        suspend fun log(limit: Int): LogDto {
            if (git("rev-parse", "--verify", "HEAD^{commit}", accepted = setOf(0, 128)).exitCode != 0) {
                return LogDto(VERSION, true)
            }
            val commits = git("log", "-n", (limit + 1).toString(), "-z", "--format=$COMMIT_FORMAT", "HEAD", "--")
                .stdout.split('\u0000').dropLast(1).chunked(7).map(::summary)
            return LogDto(VERSION, true, commits = commits.take(limit), truncated = commits.size > limit)
        }

        suspend fun branches(limit: Int): BranchListDto {
            val format = "%(refname:strip=2)%00%(HEAD)%00%(objectname)%00%(authordate:unix)%00%(subject)%00%(upstream:short)%00%(upstream:track)"
            val branches = git("for-each-ref", "--sort=refname", "--sort=-authordate", "--count=${limit + 1}",
                "--format=$format", "refs/heads").stdout.lineSequence().filter(String::isNotEmpty).map { row ->
                val fields = row.split('\u0000')
                val (name, current, sha, time, title) = fields
                val upstream = fields[5].ifEmpty { null }
                val tracking = fields[6]
                val missing = tracking == "[gone]"
                BranchDto(name, current == "*", sha.take(7), time.toLongOrNull(), title, upstream,
                    ahead = upstream?.takeUnless { missing }?.let { AHEAD.find(tracking)?.groupValues?.get(1)?.toIntOrNull() ?: 0 },
                    behind = upstream?.takeUnless { missing }?.let { BEHIND.find(tracking)?.groupValues?.get(1)?.toIntOrNull() ?: 0 },
                    upstreamMissing = upstream?.let { missing })
            }.toList()
            return BranchListDto(VERSION, true, branches = branches.take(limit), truncated = branches.size > limit)
        }

        suspend fun commit(sha: String, limit: Int): CommitDetailDto {
            if (!GitRevisions.isFullSha(sha)) throw InspectFailure("INVALID_ARGUMENT", "提交 sha 无效")
            val metadata = git("show", "--no-patch", "-z", "--format=$COMMIT_FORMAT%x00%B", "$sha^{commit}", "--",
                accepted = setOf(0, 128), allowTruncated = true)
            if (metadata.exitCode != 0) throw InspectFailure("NOT_FOUND", "提交不存在")
            val fields = metadata.stdout.split('\u0000', limit = 8)
            val message = fields[7].removeSuffix("\u0000")
            val parsed = parseDiff(git("show", "--format=", "--diff-merges=first-parent", "--root", *DIFF_OPTIONS,
                "--raw", "--numstat", "-z", "$sha^{commit}", "--").stdout)
            return CommitDetailDto(VERSION, true,
                commit = summary(fields).copy(message = message.toByteArray().takeBytes(64 * 1024)),
                files = parsed.changes.take(limit).withStats(parsed.stats), filesTruncated = parsed.changes.size > limit)
        }
    }

    private class InspectTimeout : Exception()
    private class InspectFailure(val code: String, override val message: String) : Exception(message)
    private data class LineStats(val added: Int?, val removed: Int?)
    private data class ParsedDiff(val changes: List<EntryDto>, val stats: Map<String, LineStats>)

    private companion object {
        const val VERSION = GitInspectJson.VERSION
        const val COMMIT_FORMAT = "%H%x00%an%x00%ae%x00%at%x00%ai%x00%s%x00%P"
        val DIFF_OPTIONS = arrayOf("--no-ext-diff", "--no-textconv", "--find-renames", "--no-color")
        val WORKTREE_READER = NioGitWorkTreeReader(pathFallback = true)
        val INDEX_STAGE_PRIORITY = listOf("0", "2", "3", "1")
        val AHEAD = Regex("ahead (\\d+)")
        val BEHIND = Regex("behind (\\d+)")
        val SCP_REMOTE = Regex("(?:[A-Za-z0-9._-]+@)?[A-Za-z0-9.-]+:([^?#]+)")
        val REPOSITORY_SEGMENT = Regex("[\\p{L}\\p{N}_.-]+")
        val wire = Json { encodeDefaults = true }

        fun entriesLimit(limit: Int?): Int = (limit ?: GitInspectLimits.MAX_ENTRIES).coerceIn(0, GitInspectLimits.MAX_ENTRIES)
        fun String.nulRecords(): List<String> = if (isEmpty()) emptyList() else removeSuffix("\u0000").split('\u0000')

        fun ByteArray.takeBytes(limit: Int): String = decodeToString(endIndex = minOf(size, limit))

        fun summary(fields: List<String>): CommitDto {
            val zone = fields[4].takeLast(5)
            val offset = (zone.substring(1, 3).toInt() * 60 + zone.substring(3, 5).toInt()) * 60
            return CommitDto(
                sha = fields[0], shortSha = fields[0].take(7), authorName = fields[1], authorEmail = fields[2],
                authorTime = fields[3].toLong(), authorTz = if (zone.startsWith('-')) -offset else offset,
                title = fields[5], parents = fields[6].split(' ').filter(String::isNotEmpty),
            )
        }

        fun change(path: String, code: Char, source: String?): EntryDto = when (code) {
            'A', 'C', '?' -> EntryDto(path, "added")
            'D' -> EntryDto(path, "deleted")
            'R' -> EntryDto(path, "renamed", oldPath = source)
            else -> EntryDto(path, "modified")
        }

        fun parseDiff(text: String): ParsedDiff {
            val changes = mutableListOf<EntryDto>()
            val stats = mutableMapOf<String, LineStats>()
            val records = text.nulRecords().iterator()
            while (records.hasNext()) {
                val record = records.next().trimStart('\n')
                if (record.isEmpty()) continue
                if (record.startsWith(':')) {
                    val code = record.substringAfterLast(' ').first()
                    val first = records.next()
                    val second = if (code == 'R' || code == 'C') records.next() else null
                    changes += change(second ?: first, code, first.takeIf { second != null })
                } else {
                    val (added, removed, name) = record.split('\t', limit = 3)
                    val path = name.ifEmpty { records.next(); records.next() }
                    stats[path] = LineStats(added.toIntOrNull(), removed.toIntOrNull())
                }
            }
            return ParsedDiff(changes, stats)
        }

        fun List<EntryDto>.withStats(stats: Map<String, LineStats>): List<EntryDto> = map { entry ->
            val lines = stats[entry.path]
            if (lines == null) entry else entry.copy(addedLines = lines.added, removedLines = lines.removed,
                linesSkipped = "binary".takeIf { lines.added == null && lines.removed == null })
        }
    }
}

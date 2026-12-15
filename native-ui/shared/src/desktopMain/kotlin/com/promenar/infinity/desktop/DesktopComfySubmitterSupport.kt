package com.promenar.infinity.desktop

import com.promenar.infinity.data.media.MediaLocalAccess
import com.promenar.infinity.data.mediagen.comfy.ComfyFailure
import com.promenar.infinity.data.mediagen.comfy.SubmitterPythonLaunch
import com.promenar.infinity.data.skills.AgentSkillStore
import com.promenar.infinity.data.skills.DiscoveredSkill
import com.promenar.infinity.data.skills.SkillCatalog
import com.promenar.infinity.data.skills.SkillStatus
import com.promenar.infinity.data.storage.defaultRealPathFileSystem
import com.promenar.infinity.domain.storage.ExternalFolderException
import com.promenar.infinity.domain.workspace.WorkspaceInternalPaths
import com.promenar.infinity.ui.chat.manager.skills.SubmitterImportedBundle
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val HOMEBREW_BIN = "/opt/homebrew/bin"
private const val LOCAL_BIN = "/usr/local/bin"
private const val CLT_BIN = "/Library/Developer/CommandLineTools/usr/bin"
private const val SYSTEM_BIN = "/usr/bin"

/** 启动器也由设置页同步查询，探测仅检查文件与目录。 */
internal fun resolveDesktopSubmitterPythonLaunch(
    loginPath: String = "",
    processPath: String = System.getenv("PATH").orEmpty(),
    home: File = File(System.getProperty("user.home")),
    fileExists: (File) -> Boolean = File::isFile,
    isExecutable: (File) -> Boolean = File::canExecute,
    isDirectory: (File) -> Boolean = File::isDirectory,
): SubmitterPythonLaunch? {
    val separator = File.pathSeparator
    // 相对 PATH 项会随脚本的工作目录改变含义，只保留绝对目录。
    val path = DesktopShellPath.merge(loginPath, processPath, home, isDirectory)
        .split(separator).map(::File).filter(File::isAbsolute).map(File::normalize).distinct()
    val preferredBins = listOf(File(HOMEBREW_BIN), File(LOCAL_BIN))
    val fallbackBins = listOf(File(CLT_BIN), File(SYSTEM_BIN))
    val python = (preferredBins + path.filterNot { it in fallbackBins } + fallbackBins)
        .distinct()
        .asSequence()
        .map { it.resolve("python3") }
        .firstOrNull { fileExists(it) && isExecutable(it) } ?: return null
    return SubmitterPythonLaunch(
        commandPrefix = listOf(python.path, "-B"),
        environment = mapOf("PATH" to path.joinToString(separator), "PYTHONUTF8" to "1", "LANG" to "en_US.UTF-8"),
        bundledToolsDir = null,
        platforms = setOf("macos", "darwin", "posix"),
    )
}

internal class DesktopComfySubmitterSupport(
    private val skillCatalog: SkillCatalog,
    private val resolveSessionWorkspaceDir: suspend (String) -> File?,
) {
    private val localAccess = MediaLocalAccess(defaultRealPathFileSystem())

    fun launchProvider(): SubmitterPythonLaunch? = resolveDesktopSubmitterPythonLaunch()

    /** 先核对清单与总量，再复制普通文件。单次执行的暂存目录由工作流引擎回收。 */
    suspend fun stageWorkspaceDirectory(sessionId: String, virtualDirPath: String, destDir: File): Boolean =
        withContext(Dispatchers.IO) {
            val path = virtualDirPath.trim().trimEnd('/')
            if (path.isEmpty() || !isSafePath(path)) return@withContext false
            try {
                val location = resolveLocation(sessionId, path)
                    ?.takeIf { it.skill == null || it.skill.status == SkillStatus.ENABLED }
                    ?: return@withContext false
                val source = location.resolve() ?: return@withContext false
                if (!Files.isDirectory(source, NOFOLLOW_LINKS)) return@withContext false
                val absoluteDest = destDir.absoluteFile.toPath().normalize()
                val destParent = absoluteDest.parent ?: return@withContext false
                val destination = destParent.toFile().canonicalFile.toPath().resolve(absoluteDest.fileName)
                if (destination.startsWith(source) || source.startsWith(destination)) return@withContext false
                if (Files.isSymbolicLink(destination)) return@withContext false

                val files = collectStageFiles(source)
                Files.createDirectories(destination)
                var remaining = MAX_STAGE_BYTES
                val buffer = ByteArray(64 * 1024)
                for (relative in files) {
                    currentCoroutineContext().ensureActive()
                    val target = destination.resolve(relative)
                    if (target.toFile().canonicalFile.toPath() != target) return@withContext false
                    Files.createDirectories(target.parent)
                    val inputPath = location.root.toPath().relativize(source.resolve(relative)).toString()
                    localAccess.open(location.root, inputPath).use { input ->
                        Files.newOutputStream(target, CREATE_NEW, WRITE, NOFOLLOW_LINKS).use { output ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0) break
                                if (count > remaining) throw IOException("工作区目录超过 512 MiB 暂存上限")
                                output.write(buffer, 0, count)
                                remaining -= count
                            }
                        }
                    }
                }
                true
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            } catch (_: ExternalFolderException) {
                false
            }
        }

    suspend fun readWorkspaceFile(sessionId: String, path: String): ByteArray? = withContext(Dispatchers.IO) {
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return@withContext null
        require("://" !in trimmed) { "$trimmed：不接受外部 URI，请使用工作区文件路径" }
        require(isSafePath(trimmed)) { "工作区文件路径无效：$trimmed" }
        val location = resolveLocation(sessionId, trimmed) ?: return@withContext null
        val skill = location.skill
        if (skill != null) {
            require(skill.status == SkillStatus.ENABLED) {
                "用户技能 ${skill.name} 未启用（${skill.status}），无法作为提交器源码读取"
            }
            if (location.relative != AgentSkillStore.SKILL_FILE && location.relative !in skill.files) {
                return@withContext null
            }
        }
        val file = location.resolve() ?: return@withContext null
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) return@withContext null
        val overflowMessage = if (skill == null) "工作区脚本或配套文件超过 4 MiB 读取上限：$trimmed"
        else "技能文件超过 4 MiB 读取上限：$trimmed"
        readBounded(location, MAX_READ_BYTES, overflowMessage)
    }

    /** 用户技能的启用状态和文件清单由应用当前的技能目录提供。 */
    suspend fun importSkillSubmitter(
        @Suppress("UNUSED_PARAMETER") sessionId: String,
        skillName: String,
        entryPath: String,
        includePaths: List<String>,
    ): SubmitterImportedBundle = withContext(Dispatchers.IO) {
        val name = skillName.trim()
        val skill = userSkill(name) ?: throw ComfyFailure("未找到用户技能：$name")
        if (skill.status != SkillStatus.ENABLED) {
            throw ComfyFailure("技能 $name 尚未启用或待信任：${skill.virtualDir}(${skill.status})")
        }
        val root = userSkillRoot(name) ?: throw ComfyFailure("用户技能目录不可读或存在符号链接：$name")
        val entry = normalizeSkillPath(entryPath, "skill_import.entry_path")
        require(entry.endsWith(".py")) { "skill_import.entry_path 必须是 .py 脚本：$entry" }
        val available = skill.files.filter { it != entry && !isExcludedPath(it) }
        if (entry !in skill.files || isExcludedPath(entry)) {
            throw ComfyFailure("技能 $name 中不存在入口脚本：$entry")
        }
        val support = if (includePaths.isEmpty()) {
            val entryDir = entry.substringBeforeLast('/', "")
            available.filter { isDefaultSupportFile(it, entryDir) }
        } else {
            includePaths.flatMap { raw ->
                val path = normalizeSkillPath(raw, "skill_import.include_paths")
                available.filter { it == path || it.startsWith("$path/") }.ifEmpty {
                    throw ComfyFailure("技能 $name 中未找到 include_paths：$raw")
                }
            }.distinct()
        }
        require(support.size <= 128) { "技能包导入的配套文件超过 128 个，请用 include_paths 缩小范围" }
        val entryText = readSkillBundleFile(root, entry, MAX_ENTRY_BYTES, "提交器主脚本超过 512 KiB 上限：$entry")
            .toString(Charsets.UTF_8)
        val supportFiles = linkedMapOf<String, ByteArray>()
        var remaining = MAX_SUPPORT_BYTES
        for (relative in support.sorted()) {
            val bytes = readSkillBundleFile(
                root, relative, remaining, "技能包导入的配套文件总大小超过 8 MiB，请用 include_paths 指定子目录",
            )
            supportFiles[relative] = bytes
            remaining -= bytes.size
        }
        SubmitterImportedBundle(entryFileName = entry, sourceText = entryText, supportFiles = supportFiles)
    }

    private suspend fun resolveLocation(sessionId: String, path: String): Location? {
        val absolute = path.takeIf { it.startsWith('/') }?.let { Path.of(it).normalize() }
        val userRoot = skillCatalog.userRoot
        val skillPath = when {
            path == "/mnt/skills" || path == "/skills" -> ""
            path.startsWith("/mnt/skills/") -> path.removePrefix("/mnt/skills/")
            path.startsWith("/skills/") -> path.removePrefix("/skills/")
            else -> absolute?.let { relativeToRoot(userRoot, it) }
        }
        if (skillPath != null) {
            val name = skillPath.substringBefore('/')
            val skill = userSkill(name) ?: return null
            val root = userSkillRoot(name) ?: return null
            return Location(root, skillPath.substringAfter('/', ""), skill)
        }

        val workspace = resolveSessionWorkspaceDir(sessionId) ?: return null
        val relative = when {
            path == "/workspace" -> ""
            path.startsWith("/workspace/") -> path.removePrefix("/workspace/")
            // 已知物理根之外的斜杠路径沿用工作区虚拟路径语义。
            absolute != null -> relativeToRoot(workspace, absolute) ?: path.trimStart('/')
            else -> path
        }
        return Location(workspace.canonicalFile, relative)
    }

    private suspend fun userSkill(name: String): DiscoveredSkill? {
        if (name.isBlank() || '/' in name || !isSafePath(name) || isExcludedPath(name)) return null
        return skillCatalog.scan(null).user.firstOrNull { it.name == name }
    }

    private fun userSkillRoot(name: String): File? {
        val rawRoot = skillCatalog.userRoot
        if (Files.isSymbolicLink(rawRoot.toPath())) return null
        val root = rawRoot.canonicalFile
        return Location(root, name).resolve()?.takeIf { Files.isDirectory(it, NOFOLLOW_LINKS) }?.toFile()
    }

    private fun readSkillBundleFile(root: File, relative: String, limit: Int, overflowMessage: String): ByteArray {
        val location = Location(root, relative)
        val file = location.resolve()
        if (file == null || !Files.isRegularFile(file, NOFOLLOW_LINKS)) {
            throw ComfyFailure("技能包文件不可读或存在符号链接：$relative")
        }
        return readBounded(location, limit, overflowMessage)
    }

    private fun readBounded(location: Location, limit: Int, overflowMessage: String): ByteArray =
        localAccess.open(location.root, location.relative).use { input ->
            val before = input.state()
            require(before.size <= limit) { overflowMessage }
            val bytes = input.readNBytes(limit + 1)
            require(bytes.size <= limit) { overflowMessage }
            if (input.state().revision != before.revision) throw IOException("读取期间文件发生变化：${location.relative}")
            bytes
        }

    private data class Location(val root: File, val relative: String, val skill: DiscoveredSkill? = null) {
        fun resolve(): Path? {
            if (!isSafePath(relative) || isExcludedPath(relative) || File(relative).isAbsolute) return null
            val base = root.toPath()
            val target = base.resolve(relative).normalize()
            return target.takeIf { it.startsWith(base) && it.toFile().canonicalFile.toPath() == it }
        }
    }
}

private const val MAX_STAGE_DEPTH = 4
private const val MAX_STAGE_FILES = 256
private const val MAX_STAGE_BYTES = 512L * 1024 * 1024
private const val MAX_READ_BYTES = 4 * 1024 * 1024
private const val MAX_ENTRY_BYTES = 512 * 1024
private const val MAX_SUPPORT_BYTES = 8 * 1024 * 1024

private suspend fun collectStageFiles(source: Path): List<Path> {
    val context = currentCoroutineContext()
    val files = mutableListOf<Path>()
    var size = 0L
    Files.walkFileTree(source, emptySet(), MAX_STAGE_DEPTH, object : SimpleFileVisitor<Path>() {
        override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
            context.ensureActive()
            return if (dir != source && isExcludedName(dir.fileName.toString())) FileVisitResult.SKIP_SUBTREE
            else FileVisitResult.CONTINUE
        }

        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            context.ensureActive()
            if (attrs.isRegularFile && !isExcludedName(file.fileName.toString())) {
                if (files.size >= MAX_STAGE_FILES || attrs.size() > MAX_STAGE_BYTES - size) {
                    throw IOException("工作区目录超过 256 文件或 512 MiB 暂存上限")
                }
                files.add(source.relativize(file))
                size += attrs.size()
            }
            return FileVisitResult.CONTINUE
        }
    })
    return files
}

private fun relativeToRoot(root: File, absolute: Path): String? =
    listOf(root.absoluteFile.toPath().normalize(), root.canonicalFile.toPath())
        .firstOrNull { absolute.startsWith(it) }?.relativize(absolute)?.toString()

private fun isSafePath(path: String): Boolean =
    "://" !in path && '\\' !in path && path.none(Char::isISOControl) && path.split('/').none { it == ".." }

private fun isExcludedName(name: String): Boolean =
    name.lowercase() in setOf(".git", "__pycache__", ".ds_store") ||
        name.endsWith(".pyc", ignoreCase = true) || WorkspaceInternalPaths.isReservedName(name)

private fun isExcludedPath(path: String): Boolean = path.split('/').any(::isExcludedName)

private fun normalizeSkillPath(raw: String, field: String): String {
    val path = raw.trim().replace('\\', '/').trim('/')
    require(path.isNotEmpty() && isSafePath(path) && "://" !in raw) { "$field 无效：$raw" }
    return AgentSkillStore.normalizeRelativePath(path)
}

private fun isDefaultSupportFile(path: String, entryDir: String): Boolean {
    if (path == AgentSkillStore.SKILL_FILE || path.substringAfterLast('/').startsWith("skill-icon.") ||
        path.substringBefore('/', "") in setOf("agents", "eval", "references")
    ) return false
    return path.startsWith("assets/") || if (entryDir.isEmpty()) '/' !in path else path.startsWith("$entryDir/")
}

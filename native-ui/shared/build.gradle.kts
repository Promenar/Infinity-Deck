import com.android.build.gradle.tasks.GenerateTestConfig
import com.promenar.infinity.buildlogic.FetchVerifiedFile
import com.promenar.infinity.buildlogic.LinuxRuntimeInputs
import com.promenar.infinity.buildlogic.PackagedPythonRelease
import groovy.json.JsonSlurper
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.util.HexFormat
import java.util.Properties
import javax.inject.Inject
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.LocalState
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.CommandLineArgumentProvider
import org.gradle.process.ExecOperations
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("org.jetbrains.compose")
}

abstract class CompileMacNativeDylib : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceFile: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val additionalSourceFiles: ConfigurableFileCollection

    @get:Input abstract val libraryName: Property<String>
    @get:Input abstract val frameworks: ListProperty<String>
    @get:Input abstract val extraFlags: ListProperty<String>
    @get:Input abstract val jdkHome: Property<String>
    @get:Input abstract val macOsHost: Property<Boolean>
    @get:OutputFile abstract val outputFile: RegularFileProperty
    @get:Inject abstract val execOperations: ExecOperations

    @TaskAction
    fun compile() {
        val source = sourceFile.get().asFile
        val output = outputFile.get().asFile
        val headers = File(jdkHome.get(), "include")
        check(headers.resolve("jni.h").isFile && headers.resolve("darwin/jni_md.h").isFile) {
            "构建 ${libraryName.get()} 需要包含 Darwin JNI 头文件的 JDK"
        }
        // 仅将已编译且完成临时签名的库发布到资源目录。
        val staging = File(temporaryDir, output.name)
        val arguments = listOf(
            "xcrun", "clang", "-arch", "arm64", "-mmacosx-version-min=13.0", "-O2", "-dynamiclib",
            "-I${headers.absolutePath}", "-I${headers.resolve("darwin").absolutePath}",
            "-Wl,-install_name,@rpath/${output.name}", source.absolutePath,
        ) + additionalSourceFiles.files.sortedBy { it.name }.map { it.absolutePath } +
            frameworks.get().flatMap { listOf("-framework", it) } + extraFlags.get() +
            listOf("-o", staging.absolutePath)
        execOperations.exec { commandLine(arguments) }
        execOperations.exec { commandLine("codesign", "-s", "-", "-f", staging.absolutePath) }
        output.parentFile.mkdirs()
        staging.copyTo(output, overwrite = true)
    }
}

abstract class BuildMacLlamaDylib : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val cmakeListsFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeCppFile: RegularFileProperty

    @get:Input abstract val jdkHome: Property<String>
    @get:Input abstract val macOsHost: Property<Boolean>
    @get:Input abstract val pathEnvironment: Property<String>
    @get:Input
    @get:Optional
    abstract val androidSdkDir: Property<String>

    @get:Input abstract val llamaSourceUrl: Property<String>
    @get:Input abstract val llamaSourceSha256: Property<String>
    @get:LocalState abstract val workDir: DirectoryProperty
    @get:OutputFile abstract val outputFile: RegularFileProperty
    @get:Inject abstract val execOperations: ExecOperations

    @TaskAction
    fun build() {
        val headers = File(jdkHome.get(), "include")
        check(headers.resolve("jni.h").isFile && headers.resolve("darwin/jni_md.h").isFile) {
            "构建 libinfinity_llama.dylib 需要包含 Darwin JNI 头文件的 JDK"
        }
        val cmake = findCmake()
        val directory = workDir.get().asFile
        Files.createDirectories(directory.toPath())
        val archive = directory.resolve("llama.cpp.tar.gz")
        val expectedHash = llamaSourceSha256.get().lowercase()
        ensureVerifiedArchive(archive, expectedHash)

        val source = directory.resolve("src")
        val cmakeBuild = directory.resolve("cmake-build")
        val marker = source.resolve(".infinity-llama-source-sha256")
        if (!marker.isFile || marker.readText().trim() != expectedHash || !source.resolve("CMakeLists.txt").isFile) {
            // 源码版本变化或上次解压未完成时，重新建立对应的增量构建状态。
            check(!source.exists() || source.deleteRecursively()) { "无法清理失效的 llama.cpp 源码缓存" }
            check(!cmakeBuild.exists() || cmakeBuild.deleteRecursively()) { "无法清理失效的 llama.cpp 构建缓存" }
            Files.createDirectories(source.toPath())
            execOperations.exec {
                commandLine("/usr/bin/tar", "-xzf", archive.absolutePath, "--strip-components=1", "-C", source.absolutePath)
            }
            check(source.resolve("CMakeLists.txt").isFile) { "解压后的 llama.cpp 缺少 CMakeLists.txt" }
            marker.writeText(expectedHash)
        }

        execOperations.exec {
            commandLine(
                cmake.absolutePath,
                "-S", cmakeListsFile.get().asFile.parentFile.absolutePath,
                "-B", cmakeBuild.absolutePath,
                "-DCMAKE_BUILD_TYPE=Release",
                "-DINFINITY_LLAMA_SOURCE_DIR=${source.absolutePath}",
                "-DINFINITY_NATIVE_LIB_CPP=${nativeCppFile.get().asFile.absolutePath}",
                "-DJAVA_INCLUDE_DIR=${headers.absolutePath}",
                "-DJAVA_INCLUDE_DIR2=${headers.resolve("darwin").absolutePath}",
            )
        }
        execOperations.exec {
            commandLine(
                cmake.absolutePath, "--build", cmakeBuild.absolutePath,
                "--target", "infinity_llama", "--parallel", Runtime.getRuntime().availableProcessors().toString(),
            )
        }

        val library = cmakeBuild.resolve("libinfinity_llama.dylib")
        check(library.isFile) { "CMake 未生成 libinfinity_llama.dylib" }
        val output = outputFile.get().asFile.toPath()
        Files.createDirectories(output.parent)
        // 临时文件和最终库位于同一目录，签名成功后原子发布。
        val staging = Files.createTempFile(output.parent, ".libinfinity_llama-", ".dylib")
        try {
            Files.copy(library.toPath(), staging, StandardCopyOption.REPLACE_EXISTING)
            execOperations.exec { commandLine("codesign", "-s", "-", "-f", staging.toString()) }
            Files.move(staging, output, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(staging)
        }
    }

    private fun findCmake(): File {
        val pathCandidates = pathEnvironment.get().split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { File(it, "cmake") }
        val hostCandidates = pathCandidates + listOf(File("/opt/homebrew/bin/cmake"), File("/usr/local/bin/cmake"))
        hostCandidates.firstOrNull { it.isFile && it.canExecute() }?.let { return it }

        val sdkCandidates = androidSdkDir.orNull?.let { sdk ->
            File(sdk, "cmake").listFiles().orEmpty()
                .filter { it.isDirectory }
                .sortedWith(
                    compareByDescending<File> { it.name.substringBefore('.').toIntOrNull() ?: 0 }
                        .thenByDescending { it.name.split('.').getOrNull(1)?.toIntOrNull() ?: 0 }
                        .thenByDescending { it.name.split('.').getOrNull(2)?.toIntOrNull() ?: 0 }
                        .thenByDescending { it.name },
                )
                .map { it.resolve("bin/cmake") }
        }.orEmpty()
        return sdkCandidates.firstOrNull { it.isFile && it.canExecute() }
            ?: throw GradleException("找不到 CMake，请安装 CMake 3.22.1 或更高版本，或配置 Android SDK 的 CMake")
    }

    private fun ensureVerifiedArchive(archive: File, expectedHash: String) {
        if (archive.isFile && sha256(archive) == expectedHash) return

        val partial = Files.createTempFile(archive.parentFile.toPath(), "llama.cpp-", ".part")
        try {
            val client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build()
            val request = HttpRequest.newBuilder(URI.create(llamaSourceUrl.get()))
                .timeout(Duration.ofMinutes(10))
                .build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofFile(partial))
            check(response.statusCode() == 200) { "下载 llama.cpp 源码失败：HTTP ${response.statusCode()}" }
            check(sha256(partial.toFile()) == expectedHash) { "llama.cpp 源码压缩包 SHA-256 校验失败" }
            Files.move(partial, archive.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(partial)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var count = input.read(buffer)
            while (count != -1) {
                digest.update(buffer, 0, count)
                count = input.read(buffer)
            }
        }
        return HexFormat.of().formatHex(digest.digest())
    }
}

abstract class SharedMacNativeDirArguments : CommandLineArgumentProvider {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val nativeDirectory: DirectoryProperty

    override fun asArguments(): Iterable<String> = nativeDirectory.orNull?.let {
        listOf("-Dinfinity.macos.nativeDir=${it.asFile.absolutePath}")
    }.orEmpty()
}

val isMacOsHost = providers.systemProperty("os.name").orNull?.startsWith("Mac") == true
val macNativeResourceRoot = layout.buildDirectory.dir("generated/macosNative")
val macNativeDirectory = macNativeResourceRoot.map { it.dir("native/macos-arm64") }
val nativeJavaHome = providers.systemProperty("java.home")

val buildMacChromeDylib = tasks.register<CompileMacNativeDylib>("buildMacChromeDylib") {
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/macchrome/MacChrome.m"))
    libraryName.set("macchrome")
    frameworks.set(listOf("Cocoa", "CoreGraphics", "QuartzCore", "ServiceManagement", "UserNotifications"))
    extraFlags.set(listOf("-fobjc-arc"))
    outputFile.set(macNativeDirectory.map { it.file("libmacchrome.dylib") })
}
val buildWkBridgeDylib = tasks.register<CompileMacNativeDylib>("buildWkBridgeDylib") {
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/wkbridge/WkBridge.m"))
    libraryName.set("wkbridge")
    frameworks.set(listOf("Cocoa", "WebKit", "QuartzCore", "PDFKit"))
    extraFlags.set(listOf("-fobjc-arc"))
    outputFile.set(macNativeDirectory.map { it.file("libwkbridge.dylib") })
}
val buildMacPtyDylib = tasks.register<CompileMacNativeDylib>("buildMacPtyDylib") {
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/macpty/MacPty.c"))
    libraryName.set("macpty")
    frameworks.set(emptyList())
    extraFlags.set(listOf("-std=c11", "-lutil"))
    outputFile.set(macNativeDirectory.map { it.file("libmacpty.dylib") })
}
val buildMacCameraDylib = tasks.register<CompileMacNativeDylib>("buildMacCameraDylib") {
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/maccamera/MacQrCamera.m"))
    libraryName.set("maccamera")
    frameworks.set(listOf("AVFoundation", "CoreMedia", "CoreVideo", "CoreGraphics", "Foundation", "Vision"))
    extraFlags.set(listOf("-fobjc-arc"))
    outputFile.set(macNativeDirectory.map { it.file("libmaccamera.dylib") })
}
val buildMacAudioDylib = tasks.register<CompileMacNativeDylib>("buildMacAudioDylib") {
    sourceFile.set(layout.projectDirectory.file("src/desktopMain/native/macaudio/MacAudioCapture.m"))
    additionalSourceFiles.from(
        layout.projectDirectory.file("src/desktopMain/native/macaudio/MacAudioArchive.m"),
        layout.projectDirectory.file("src/desktopMain/native/macaudio/MacAudioPlayback.m"),
    )
    libraryName.set("macaudio")
    frameworks.set(listOf("AVFoundation", "CoreMedia", "CoreAudio", "AudioToolbox", "AppKit", "Foundation"))
    extraFlags.set(listOf("-fobjc-arc"))
    outputFile.set(macNativeDirectory.map { it.file("libmacaudio.dylib") })
}
tasks.withType<CompileMacNativeDylib>().configureEach {
    group = "build"
    jdkHome.set(nativeJavaHome)
    macOsHost.set(isMacOsHost)
    onlyIf("仅 macOS 主机具备 Apple 系统框架") { (it as CompileMacNativeDylib).macOsHost.get() }
}

val macLlamaAndroidSdkDir = providers.environmentVariable("ANDROID_HOME").filter { it.isNotBlank() }
    .orElse(providers.environmentVariable("ANDROID_SDK_ROOT").filter { it.isNotBlank() })
    .orElse(
        providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText
            .map { content -> Properties().apply { load(content.reader()) }.getProperty("sdk.dir", "") }
            .filter { it.isNotBlank() },
    )
    .orElse(providers.systemProperty("user.home").map { File(it, "Library/Android/sdk").absolutePath })

val buildMacLlamaDylib = tasks.register<BuildMacLlamaDylib>("buildMacLlamaDylib") {
    group = "build"
    description = "构建 Apple Silicon Metal 加速的 llama.cpp JNI 库"
    cmakeListsFile.set(layout.projectDirectory.file("src/desktopMain/native/macllama/CMakeLists.txt"))
    nativeCppFile.set(layout.projectDirectory.file("../app/src/main/cpp/native-lib.cpp"))
    jdkHome.set(nativeJavaHome)
    macOsHost.set(isMacOsHost)
    pathEnvironment.set(providers.environmentVariable("PATH").orElse(""))
    androidSdkDir.set(macLlamaAndroidSdkDir)
    llamaSourceUrl.convention("https://codeload.github.com/ggml-org/llama.cpp/tar.gz/36ee3caf7aa2dcb0210bedab1b61ee9f269765d3")
    llamaSourceSha256.convention("f10eaf455fff10745f702a78760ea42c00a482db1ad6be16136de9b744653deb")
    workDir.set(layout.buildDirectory.dir("macLlamaBuild"))
    outputFile.set(macNativeDirectory.map { it.file("libinfinity_llama.dylib") })
    onlyIf("仅 macOS 主机具备 Apple Metal 工具链") { (it as BuildMacLlamaDylib).macOsHost.get() }
}

val buildMacNativeDylibs = tasks.register("buildMacNativeDylibs") {
    group = "build"
    dependsOn(buildMacChromeDylib, buildWkBridgeDylib, buildMacPtyDylib, buildMacCameraDylib, buildMacAudioDylib, buildMacLlamaDylib)
}
tasks.matching { it.name == "desktopProcessResources" || it.name == "desktopJar" }.configureEach {
    dependsOn(buildMacNativeDylibs)
}
tasks.withType<Test>().matching { it.name == "desktopTest" }.configureEach {
    dependsOn(buildMacNativeDylibs)
    if (isMacOsHost) {
        jvmArgumentProviders.add(objects.newInstance<SharedMacNativeDirArguments>().apply {
            nativeDirectory.set(macNativeDirectory)
        })
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.promenar.infinity.resources"
    generateResClass = always
}

/** 仅访问任务自身输出，避免执行阶段捕获构建脚本和 Project。 */
class WriteDesktopAssetIndex : Action<Task> {
    override fun execute(task: Task) {
        val directory = (task as Sync).destinationDir
        val index = directory.resolve("_asset_index.txt")
        val entries = directory.walkTopDown().filter { it.isFile && it != index }
            .map { it.relativeTo(directory).invariantSeparatorsPath }.sorted().toList()
        index.writeText(entries.joinToString("\n", postfix = "\n"), Charsets.UTF_8)
    }
}

val desktopSharedAssetRoot = layout.buildDirectory.dir("generated/desktopSharedAssets")
val syncDesktopSharedAssets = tasks.register<Sync>("syncDesktopSharedAssets") {
    description = "为桌面端同步 Android 资产及 JAR 内目录索引。"
    from(layout.projectDirectory.dir("src/androidMain/assets"))
    from(layout.projectDirectory.dir("../app/python/site")) {
        include("infinity_git.py", "infinity_git_numstat.py")
        into("git-inspect")
    }
    into(desktopSharedAssetRoot.map { it.dir("infinity-assets") })
    doLast(WriteDesktopAssetIndex())
}
tasks.matching { it.name in setOf("desktopProcessResources", "desktopJar", "desktopTest") }.configureEach {
    dependsOn(syncDesktopSharedAssets)
}

abstract class GenerateCurrentRoomSchemaContracts : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val schemaFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val schemas = schemaFiles.files.map { file ->
            (JsonSlurper().parseText(file.readText()) as Map<*, *>).objectMap("database")
        }.sortedBy { (it.requiredValue("version") as Number).toInt() }
        require(schemas.map { (it.requiredValue("version") as Number).toInt() } == (18..42).toList()) {
            "完整数据库校验必须包含 v18 至 v42 的导出合同"
        }
        val source = buildString {
            appendLine("package com.promenar.infinity.data.local.db")
            appendLine()
            appendLine("// 由导出的 Room schema 构建生成，禁止手工维护字段白名单。")
            appendLine("internal object GeneratedCurrentRoomSchemas {")
            appendLine("    val schemas: Map<Int, ExportedRoomSchema> by lazy {")
            appendLine("        mapOf(${schemas.joinToString { "${it["version"]} to schema${it["version"]}()" }})")
            appendLine("    }")
            schemas.forEach { schema ->
                val version = (schema.requiredValue("version") as Number).toInt()
                val tables = schema.objectList("entities")
                appendLine("    private fun schema$version() = ExportedRoomSchema(")
                appendLine("        ${quote(schema.requiredValue("identityHash") as String)},")
                appendLine("        ${list(tables.indices.map { "schema${version}Table$it()" })},")
                appendLine("    )")
                tables.forEachIndexed { tableIndex, table ->
                    val name = table.requiredValue("tableName") as String
                    val primaryKey = table.objectMap("primaryKey").stringList("columnNames")
                    appendLine("    private fun schema${version}Table$tableIndex() = ExportedRoomTable(")
                    appendLine("        ${quote(name)},")
                    appendLine("        ${list(table.objectList("fields").map { field ->
                        val column = field.requiredValue("columnName") as String
                        val default = (field["defaultValue"] as? String)?.let(::quote) ?: "null"
                        "ExportedRoomColumn(${quote(column)}, ${quote(field.requiredValue("affinity") as String)}, " +
                            "${field["notNull"] == true}, ${primaryKey.indexOf(column) + 1}, $default)"
                    })},")
                    appendLine("        ${list(table.objectList("indices").map { index ->
                        val columns = index.stringList("columnNames")
                        val orders = index.stringList("orders").ifEmpty { List(columns.size) { "ASC" } }
                        require(orders.size == columns.size) { "索引排序与列数量不匹配" }
                        "ExportedRoomIndex(${quote(index.requiredValue("name") as String)}, ${index["unique"] == true}, " +
                            "${list(columns.map(::quote))}, ${list(orders.map(::quote))}, " +
                            "${quote((index.requiredValue("createSql") as String).replace("\${TABLE_NAME}", name))})"
                    })},")
                    appendLine("        ${list(table.objectList("foreignKeys").map { key ->
                        "ExportedRoomForeignKey(${quote(key.requiredValue("table") as String)}, " +
                            "${quote(key.requiredValue("onDelete") as String)}, ${quote(key.requiredValue("onUpdate") as String)}, " +
                            "${list(key.stringList("columns").map(::quote))}, " +
                            "${list(key.stringList("referencedColumns").map(::quote))})"
                    })},")
                    val ftsSql = if (table.containsKey("ftsVersion")) {
                        quote((table.requiredValue("createSql") as String).replace("\${TABLE_NAME}", name))
                    } else "null"
                    appendLine("        $ftsSql,")
                    appendLine("    )")
                }
            }
            appendLine("}")
        }
        val output = outputDirectory.file(
            "com/promenar/infinity/data/local/db/GeneratedCurrentRoomSchemas.kt",
        ).get().asFile
        output.parentFile.mkdirs()
        output.writeText(source)
    }

    private fun Map<*, *>.requiredValue(key: String): Any = requireNotNull(this[key]) { "导出 schema 缺少必填字段：$key" }
    private fun Map<*, *>.objectMap(key: String) = requiredValue(key) as Map<*, *>
    private fun Map<*, *>.objectList(key: String) = (get(key) as? List<*>)?.map { it as Map<*, *> }.orEmpty()
    private fun Map<*, *>.stringList(key: String) = (get(key) as? List<*>)?.map { it as String }.orEmpty()
    private fun list(values: List<String>) = values.joinToString(", ", "listOf(", ")")
    private fun quote(value: String): String = buildString {
        append('"')
        value.forEach { character ->
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '$' -> { append('\\'); append('$') }
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(character)
            }
        }
        append('"')
    }
}

abstract class GenerateBuildConfigShim : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appBuildFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val linuxRuntimeFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val packagedPythonFile: RegularFileProperty

    @get:Input
    abstract val gitCommitShort: Property<String>

    @get:Input
    abstract val githubOAuthClientId: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val (versionCode, versionName) = parseVersion(appBuildFile.get().asFile)
        val linuxRuntime = LinuxRuntimeInputs.load(linuxRuntimeFile.get().asFile.toPath())
        val packagedPython = PackagedPythonRelease.load(packagedPythonFile.get().asFile.toPath())
        val fields = linkedMapOf(
            "DEBUG" to "true",
            "APPLICATION_ID" to quote("com.promenar.infinity.debug"),
            "BUILD_TYPE" to quote("debug"),
            "FLAVOR" to quote("sideload"),
            "VERSION_CODE" to versionCode.toString(),
            "VERSION_NAME" to quote(versionName),
            "DISTRIBUTION" to quote("sideload"),
            "ALL_FILES_ACCESS_AVAILABLE" to "true",
            "EXACT_ALARM_AVAILABLE" to "true",
            "LOCAL_INFERENCE_AVAILABLE" to "true",
            "PACKAGED_PYTHON_VERSION" to quote(packagedPython.version),
            "LINUX_ALPINE_VERSION" to quote(linuxRuntime.getProperty("alpine.version")),
            "LINUX_PROOT_VERSION" to quote(linuxRuntime.getProperty("proot.version")),
            "LINUX_ROOTFS_SHA256" to quote(linuxRuntime.getProperty("alpine.sha256")),
            "LINUX_ROOTFS_ASSET" to quote(linuxRuntime.getProperty("alpine.asset")),
            "LINUX_ROOTFS_UNPACKED_BYTES" to "${linuxRuntime.getProperty("alpine.unpackedBytes").toLong()}L",
            "GIT_COMMIT_SHORT" to quote(gitCommitShort.get()),
            "GITHUB_OAUTH_CLIENT_ID" to quote(githubOAuthClientId.get()),
        )
        val source = buildString {
            appendLine("package com.promenar.infinity")
            appendLine()
            appendLine("// 优先读取安装变体的配置，独立宿主测试使用侧载 Debug 默认值。")
            appendLine("object BuildConfig {")
            appendLine("    private val appConfig = try {")
            appendLine("        Class.forName(\"com.promenar.infinity.app.BuildConfig\")")
            appendLine("    } catch (_: ClassNotFoundException) {")
            appendLine("        null")
            appendLine("    }")
            appendLine()
            appendLine("    private inline fun <reified T : Any> value(name: String, fallback: T): T =")
            appendLine("        appConfig?.let { it.getField(name).get(null) as T } ?: fallback")
            appendLine()
            fields.forEach { (name, fallback) ->
                appendLine("    @JvmField val $name = value(\"$name\", $fallback)")
            }
            appendLine("}")
        }
        val output = outputDirectory.file("com/promenar/infinity/BuildConfig.kt").get().asFile
        output.parentFile.mkdirs()
        output.writeText(source)
    }

    private fun quote(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")}\""

    private fun parseVersion(file: File): Pair<Int, String> {
        val content = file.readText(Charsets.UTF_8)
        val versionCode = Regex("""versionCode\s*=\s*(\d+)""").find(content)?.groupValues?.get(1)?.toIntOrNull()
            ?: error("无法从 ${file.path} 解析 versionCode")
        val versionName = Regex("""versionName\s*=\s*"([^"]+)"""").find(content)?.groupValues?.get(1)
            ?: error("无法从 ${file.path} 解析 versionName")
        return versionCode to versionName
    }
}

abstract class GenerateDesktopBuildInfo : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appBuildFile: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val desktopBuildFile: RegularFileProperty

    @get:Input
    abstract val gitCommitShort: Property<String>

    @get:Input
    abstract val githubOAuthClientId: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val appContent = appBuildFile.get().asFile.readText(Charsets.UTF_8)
        val versionCode = Regex("""versionCode\s*=\s*(\d+)""").find(appContent)?.groupValues?.get(1)?.toIntOrNull()
            ?: error("无法解析 versionCode")
        val desktopContent = desktopBuildFile.get().asFile.readText(Charsets.UTF_8)
        val versionName = Regex("""(?m)^\s*packageVersion\s*=\s*"([^"]+)"""").find(desktopContent)?.groupValues?.get(1)
            ?: error("无法解析桌面端 packageVersion")
        fun quote(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")}\""
        val source = buildString {
            appendLine("package com.promenar.infinity.distribution")
            appendLine()
            appendLine("// 由 Gradle 自动生成：VERSION_CODE 取自 app/build.gradle.kts，VERSION_NAME 取自 desktopApp/build.gradle.kts 的 packageVersion。")
            appendLine("internal object DesktopGeneratedBuildInfo {")
            appendLine("    const val VERSION_CODE: Int = $versionCode")
            appendLine("    const val VERSION_NAME: String = ${quote(versionName)}")
            appendLine("    const val GIT_COMMIT_SHORT: String = ${quote(gitCommitShort.get())}")
            appendLine("    const val GITHUB_OAUTH_CLIENT_ID: String = ${quote(githubOAuthClientId.get())}")
            appendLine("}")
        }
        val output = outputDirectory.file("com/promenar/infinity/distribution/DesktopGeneratedBuildInfo.kt").get().asFile
        output.parentFile.mkdirs()
        output.writeText(source, Charsets.UTF_8)
    }
}

val schemaDirectory = layout.projectDirectory.dir("schemas")
val currentRoomSchemaContracts = tasks.register<GenerateCurrentRoomSchemaContracts>("generateCurrentRoomSchemaContracts") {
    group = "build setup"
    description = "依据 v18 至 v42 导出版本生成完整数据库结构校验合同。"
    schemaFiles.from((18..42).map { version ->
        schemaDirectory.file("com.promenar.infinity.data.local.db.InfinityDatabase/$version.json")
    })
    outputDirectory.set(layout.buildDirectory.dir("generated/sources/currentRoomSchemaContracts"))
}

val androidRoot = rootProject.layout.projectDirectory
val gitCommit = providers.exec {
    commandLine("git", "rev-parse", "--short=7", "HEAD")
    workingDir = androidRoot.asFile
    isIgnoreExitValue = true
}.standardOutput.asText.map { output ->
    output.trim().takeIf { Regex("[0-9a-f]{7,40}").matches(it) } ?: "unknown"
}
val oauthClientId = providers.gradleProperty("infinity.githubOAuthClientId").orElse("").map { value ->
    require(value.isEmpty() || value.matches(Regex("[A-Za-z0-9._-]+"))) {
        "Gradle 属性 infinity.githubOAuthClientId 格式不正确：只允许字母、数字、点、下划线和连字符"
    }
    value
}
val buildConfigShim = tasks.register<GenerateBuildConfigShim>("generateBuildConfigShim") {
    group = "build setup"
    description = "生成读取应用安装变体配置的 BuildConfig 桥接类。"
    appBuildFile.set(androidRoot.file("app/build.gradle.kts"))
    linuxRuntimeFile.set(androidRoot.file("app/linux/linux-runtime.properties"))
    packagedPythonFile.set(androidRoot.file("app/python/python-android.properties"))
    gitCommitShort.set(gitCommit)
    githubOAuthClientId.set(oauthClientId)
    outputDirectory.set(layout.buildDirectory.dir("generated/sources/buildConfigShim"))
}

val desktopBuildInfo = tasks.register<GenerateDesktopBuildInfo>("generateDesktopBuildInfo") {
    group = "build setup"
    description = "从 app/build.gradle.kts（versionCode）与 desktopApp/build.gradle.kts（packageVersion）生成桌面端版本与构建元信息。"
    appBuildFile.set(androidRoot.file("app/build.gradle.kts"))
    desktopBuildFile.set(androidRoot.file("desktopApp/build.gradle.kts"))
    gitCommitShort.set(gitCommit)
    githubOAuthClientId.set(oauthClientId)
    outputDirectory.set(layout.buildDirectory.dir("generated/sources/desktopBuildInfo"))
}

val recordingInputs = File(gradle.gradleUserHomeDir, "caches/infinity-recording")
val sherpaAndroidAar = tasks.register<FetchVerifiedFile>("fetchSherpaAndroidAar") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-2.0.4.aar")
    sha256.set("1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc")
    outputFile.set(recordingInputs.resolve("sherpa-onnx-2.0.4.aar"))
}
val sherpaAndroidFiles = files(sherpaAndroidAar.flatMap { it.outputFile }).builtBy(sherpaAndroidAar)
val sherpaJvmJar = tasks.register<FetchVerifiedFile>("fetchSherpaJvmJar") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-jvm-2.0.4.jar")
    sha256.set("fcafcfc2f038d3b6837f6169fb1a1ff58fa67d75dc1461b0045a9f40669df899")
    outputFile.set(recordingInputs.resolve("sherpa-onnx-jvm-2.0.4.jar"))
}
val sherpaMacosArm64NativeJar = tasks.register<FetchVerifiedFile>("fetchSherpaMacosArm64NativeJar") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/sherpa-onnx-native-lib-osx-aarch64-2.0.4.jar")
    sha256.set("6c5236d7304ccbd48440b415e5da5e8e9f38b0f1be46a297e703ed2399202b92")
    outputFile.set(recordingInputs.resolve("sherpa-onnx-native-lib-osx-aarch64-2.0.4.jar"))
}
val sherpaDesktopFiles = files(
    sherpaJvmJar.flatMap { it.outputFile },
    sherpaMacosArm64NativeJar.flatMap { it.outputFile },
).builtBy(sherpaJvmJar, sherpaMacosArm64NativeJar)
val androidComposeBom = dependencies.platform("androidx.compose:compose-bom:2026.06.00")

kotlin {
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "com.promenar.infinity"
        compileSdk = 37
        minSdk = 31
        withJava()
        androidResources { enable = true }
        withHostTest { isIncludeAndroidResources = true }
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            optIn.add("androidx.compose.ui.ExperimentalComposeUiApi")
        }
    }

    applyDefaultHierarchyTemplate {
        common {
            group("jvmShared") {
                withCompilations { it.target.platformType == org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.androidJvm }
                withJvm()
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // 共享资源访问器及其基类均由 commonMain 提供，对上游 :app / :desktopApp 透出 StringResource 等公开类型。
            api("org.jetbrains.compose.components:components-resources:1.12.2")
        }
        val jvmSharedMain by getting
        jvmSharedMain.dependencies {
            implementation("org.jetbrains.compose.ui:ui-backhandler:1.12.2")
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
            implementation("org.jetbrains.androidx.navigation:navigation-compose:2.10.0")
            implementation("io.coil-kt.coil3:coil-compose:3.6.3")
            implementation("io.coil-kt.coil3:coil-network-okhttp:3.6.3")
            implementation("io.coil-kt.coil3:coil-svg:3.6.3")
            implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.46.0")
            implementation("com.mikepenz:multiplatform-markdown-renderer-coil3:0.46.0")
            implementation("com.mikepenz:multiplatform-markdown-renderer-code:0.46.0")
            implementation("com.materialkolor:material-color-utilities:6.1.0")
            implementation("org.jetbrains.compose.runtime:runtime:1.12.2")
            implementation("org.jetbrains.compose.foundation:foundation:1.12.2")
            implementation("org.jetbrains.compose.ui:ui:1.12.2")
            implementation("org.jetbrains.compose.animation:animation:1.12.2")
            implementation("org.jetbrains.compose.material3:material3:1.9.0")
            implementation("org.jetbrains.compose.material:material-icons-extended:1.7.3")
            implementation("org.apache.commons:commons-compress:1.28.0")
            implementation("io.github.dokar3:quickjs-kt:1.0.17")
            implementation("com.squareup.okhttp3:okhttp:4.12.0")
            implementation("com.squareup.okhttp3:okhttp-sse:4.12.0")
            implementation("io.ktor:ktor-client-okhttp:3.6.1")
            implementation("io.ktor:ktor-client-content-negotiation:3.6.1")
            implementation("io.ktor:ktor-serialization-kotlinx-json:3.6.1")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            implementation("com.google.zxing:core:3.5.4")
            implementation("androidx.room:room-runtime:2.8.5")
            implementation("androidx.sqlite:sqlite:2.7.1")
            implementation("org.jetbrains:markdown:0.7.17")
            implementation("org.jsoup:jsoup:1.17.2")
            implementation("org.apache.poi:poi-ooxml:5.2.5")
            implementation("org.apache.poi:poi-scratchpad:5.2.5")
            implementation("com.github.mwiede:jsch:2.28.8")
            implementation("org.bouncycastle:bcprov-jdk15to18:1.86")
            implementation("org.bouncycastle:bcpkix-jdk15to18:1.86")
            implementation("org.bouncycastle:bcutil-jdk15to18:1.86")
            implementation("org.jmdns:jmdns:3.6.5")
        }

        androidMain {
            if (providers.gradleProperty("infinity.pluginLab").orNull in setOf("split", "linux", "full")) {
                kotlin.srcDir("src/pluginBench/kotlin")
            }
            kotlin.srcDir(currentRoomSchemaContracts.flatMap { it.outputDirectory })
            kotlin.srcDir(buildConfigShim.flatMap { it.outputDirectory })

            dependencies {
                implementation(sherpaAndroidFiles)
                implementation(androidComposeBom)
                implementation("androidx.compose.ui:ui")
                implementation("androidx.compose.material3:material3")
                implementation("com.google.android.material:material:1.13.0")
                implementation("androidx.compose.ui:ui-tooling-preview")
                implementation("androidx.compose.material:material-icons-extended")
                implementation("androidx.activity:activity-compose:1.13.0")
                implementation("androidx.navigationevent:navigationevent-compose:1.1.2")
                implementation("androidx.lifecycle:lifecycle-process:2.11.0")
                implementation("androidx.core:core-ktx:1.12.0")
                implementation("androidx.appcompat:appcompat:1.6.1")
                implementation("androidx.webkit:webkit:1.18.0")
                implementation("androidx.profileinstaller:profileinstaller:1.4.1")
                implementation("io.ktor:ktor-client-android:3.6.1")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
                implementation("io.coil-kt.coil3:coil:3.6.3")
                implementation("io.coil-kt.coil3:coil-video:3.6.3")
                val cameraXVersion = "1.7.0"
                implementation("androidx.camera:camera-core:$cameraXVersion")
                implementation("androidx.camera:camera-camera2:$cameraXVersion")
                implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
                implementation("androidx.camera:camera-view:$cameraXVersion")
                val media3Version = "1.11.1"
                implementation("androidx.media3:media3-exoplayer:$media3Version")
                implementation("androidx.media3:media3-transformer:$media3Version")
                implementation("androidx.media3:media3-effect:$media3Version")
                implementation("androidx.media3:media3-ui-compose-material3:$media3Version")
                implementation("androidx.room:room-ktx:2.8.5")
                implementation("com.tom-roush:pdfbox-android:2.0.27.0")
                implementation("com.termux.termux-app:terminal-emulator:0.118.0")
                implementation("com.termux.termux-app:terminal-view:0.118.0")
            }
        }

        val desktopMain by getting {
            kotlin.srcDir(desktopBuildInfo.map { it.outputDirectory })
            resources.srcDir(macNativeResourceRoot)
            resources.srcDir(desktopSharedAssetRoot)
        }
        desktopMain.dependencies {
            implementation("org.apache.pdfbox:pdfbox:2.0.32")
            implementation(sherpaDesktopFiles)
            implementation(compose.desktop.currentOs)
            implementation("androidx.sqlite:sqlite-bundled:2.7.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
        }

        val desktopTest by getting {
            resources.srcDir(schemaDirectory)
        }
        desktopTest.dependencies {
            implementation("org.bouncycastle:bcprov-jdk15to18:1.86")
            implementation("org.bouncycastle:bcpkix-jdk15to18:1.86")
            implementation("org.bouncycastle:bcutil-jdk15to18:1.86")
            implementation("org.junit.jupiter:junit-jupiter:5.10.1")
            implementation("org.junit.vintage:junit-vintage-engine:5.10.1")
            runtimeOnly("org.junit.platform:junit-platform-launcher:1.10.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
            implementation("io.ktor:ktor-client-mock:3.6.1")
            implementation("com.google.truth:truth:1.2.0")
            implementation("junit:junit:4.13.2")
        }

        getByName("androidHostTest").dependencies {
            // 让宿主测试先加载与产品一致的 Bouncy Castle，避免 Robolectric 的旧版抢占类路径。
            implementation("org.bouncycastle:bcprov-jdk15to18:1.86")
            implementation("org.bouncycastle:bcpkix-jdk15to18:1.86")
            implementation("org.bouncycastle:bcutil-jdk15to18:1.86")
            implementation("androidx.room:room-testing:2.8.5")
            implementation("org.apache.sshd:sshd-core:2.16.0")
            implementation("org.apache.sshd:sshd-sftp:2.16.0")
            implementation("org.junit.jupiter:junit-jupiter:5.10.1")
            implementation("org.junit.vintage:junit-vintage-engine:5.10.1")
            runtimeOnly("org.junit.platform:junit-platform-launcher:1.10.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
            implementation("io.ktor:ktor-client-mock:3.6.1")
            implementation("com.google.truth:truth:1.2.0")
            implementation("io.mockk:mockk:1.13.12")
            implementation("app.cash.turbine:turbine:1.1.0")
            implementation("org.robolectric:robolectric:4.11.1")
            implementation("androidx.test.ext:junit:1.3.0")
            implementation("androidx.test:core:1.7.0")
            implementation("junit:junit:4.13.2")
        }
    }
}

dependencies {
    add("kspAndroid", "androidx.room:room-compiler:2.8.5")
    add("kspDesktop", "androidx.room:room-compiler:2.8.5")
}

ksp {
    arg("room.schemaLocation", schemaDirectory.asFile.path)
}

tasks.matching { it.name == "extractAndroidMainAnnotations" }.configureEach {
    dependsOn("kspAndroidMain")
}

// 宿主 JVM 使用桌面 JNI，Android 应用继续使用 Android JNI。
configurations.matching { it.name.contains("HostTest") && it.name.endsWith("RuntimeClasspath") }.configureEach {
    resolutionStrategy.dependencySubstitution {
        substitute(module("io.github.dokar3:quickjs-kt-android"))
            .using(module("io.github.dokar3:quickjs-kt-jvm:1.0.17"))
    }
}

tasks.withType<GenerateTestConfig>().matching { it.name == "generateAndroidHostTestConfig" }.configureEach {
    val moduleDir = layout.projectDirectory.asFile
    inputs.property("infinity.testConfigModulePath", moduleDir.absolutePath)
    doLast {
        val configTask = this as GenerateTestConfig
        // AGP 通过 Worker 写文件，追加动作须等该 Worker 完成再读取。
        configTask.workerExecutor.await()
        val config = configTask.outputDirectory.file("com/android/tools/test_config.properties").get().asFile
        val properties = Properties().apply { config.reader().use { load(it) } }
        properties.stringPropertyNames()
            .filter { it.startsWith("android_") && it != "android_custom_package" }
            .forEach { key ->
                val path = File(properties.getProperty(key))
                if (!path.isAbsolute) properties.setProperty(key, moduleDir.resolve(path).normalize().path)
            }
        // 去掉 Properties.store 生成的时间戳，保持同一输入的输出稳定。
        val output = ByteArrayOutputStream().also { properties.store(it, null) }
        config.writeText(output.toString(Charsets.ISO_8859_1).substringAfter('\n'), Charsets.ISO_8859_1)
    }
}

val testWorkingDir = androidRoot.asFile
val maxDefaultForks = if (providers.environmentVariable("CI").orNull.equals("true", ignoreCase = true)) 8 else 12
val unitTestForks = providers.gradleProperty("infinity.unitTestForks").orNull?.toIntOrNull()
    ?: (Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, maxDefaultForks)
tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    workingDir = testWorkingDir
    maxHeapSize = "1g"
    maxParallelForks = unitTestForks
    // MINA 的 NIO SPI 与 JDK 保持同一加载器，TLS 使用 JDK 提供者。
    systemProperty("org.robolectric.packagesToNotAcquire", "org.apache.sshd.")
    systemProperty("robolectric.conscryptMode", "OFF")
}

val realLlmEnvironmentNames = listOf(
    "INFINITY_TEST_LLM_BASE_URL",
    "INFINITY_TEST_LLM_API_KEY",
    "INFINITY_TEST_LLM_MULTIMODAL_MODEL",
    "INFINITY_TEST_LLM_FAST_TEXT_MODEL",
    "INFINITY_TEST_LLM_REASONING_MODEL",
    "INFINITY_TEST_LLM_BALANCED_MULTIMODAL_MODEL",
)
afterEvaluate {
    if (providers.gradleProperty("infinity.deviceE2e").orNull?.toBoolean() == true) return@afterEvaluate
    val hostTest = tasks.named<Test>("testAndroidHostTest")
    tasks.register<Test>("localGatewayIntegrationTest") {
        group = "verification"
        description = "显式测试本机无密钥聚合网关的五个模型；只发送有界合成文本与工具夹具。"
        testClassesDirs = hostTest.get().testClassesDirs
        classpath = hostTest.get().classpath
        filter { includeTestsMatching("*LocalGatewayIntegrationTest") }
        systemProperty("infinity.localGatewayIntegration", "true")
        providers.gradleProperty("infinity.localGatewayModels").orNull?.let {
            systemProperty("infinity.localGatewayModels", it)
        }
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
        maxParallelForks = 1
        testLogging { showStandardStreams = false }
    }
    tasks.register<Test>("realLlmIntegrationTest") {
        group = "verification"
        description = "显式运行真实 LLM 集成测试；凭证仅从允许的进程环境变量读取。"
        val configured = realLlmEnvironmentNames.all {
            providers.environmentVariable(it).orNull?.isNotBlank() == true
        }
        testClassesDirs = hostTest.get().testClassesDirs
        classpath = hostTest.get().classpath
        filter {
            includeTestsMatching("*RealLlmProviderIntegrationTest")
            isFailOnNoMatchingTests = true
        }
        failOnNoDiscoveredTests.set(true)
        systemProperty("infinity.realLlmIntegration", "true")
        maxParallelForks = 1
        failFast = true
        // 显式真实网络门禁每次调用都必须重跑，禁止复用旧模型、旧凭据或旧服务状态的结果。
        outputs.upToDateWhen { false }
        outputs.cacheIf { false }
        reports.html.required.set(false)
        reports.junitXml.required.set(false)
        testLogging {
            showExceptions = false
            showCauses = false
            showStackTraces = false
            showStandardStreams = false
        }
        onlyIf { task ->
            if (!configured) task.logger.lifecycle("集成测试凭据不可用")
            configured
        }
    }
}

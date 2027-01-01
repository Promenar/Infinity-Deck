package com.promenar.infinity.data.exec

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/** 直接验证 APK 中的 Git 在 Android 应用 UID 下无需预设提交者也能写入克隆引用日志。 */
@RunWith(AndroidJUnit4::class)
class PackagedGitDeviceTest {
    @Test
    fun localCloneWithoutConfiguredIdentityChecksOutHeadAndIndex() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tools = PackagedHostTools(File(context.applicationInfo.nativeLibraryDir))
        assumeTrue("当前渠道或架构未打包宿主 Git", tools.isGitAvailable)
        val git = tools.availableTools().getValue("git")
        val root = Files.createTempDirectory(context.cacheDir.toPath(), "git-clone-").toFile()
        try {
            val bin = root.resolve("bin").apply { mkdir() }
            val templates = root.resolve("templates").apply { mkdir() }
            for (name in listOf("git", "git-upload-pack")) {
                Files.createSymbolicLink(bin.resolve(name).toPath(), git.toPath())
            }
            val output = root.resolve("output")
            fun runGit(vararg args: String): String {
                val process = ProcessBuilder(listOf(git.path) + args).apply {
                    directory(root)
                    redirectErrorStream(true)
                    redirectOutput(output)
                    environment().apply {
                        clear()
                        put("HOME", root.path)
                        put("PATH", "/system/bin")
                        put("GIT_EXEC_PATH", bin.path)
                        put("GIT_TEMPLATE_DIR", templates.path)
                        put("GIT_CONFIG_NOSYSTEM", "1")
                        put("GIT_CONFIG_GLOBAL", "/dev/null")
                    }
                }.start()
                if (!process.waitFor(30, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    error("宿主 Git 超时")
                }
                val text = output.readText().trim()
                assertWithMessage(text).that(process.exitValue()).isEqualTo(0)
                return text
            }

            runGit("init", "-b", "main", "source")
            root.resolve("source/a.txt").writeText("hello\n")
            runGit("-C", "source", "add", "a.txt")
            runGit("-C", "source", "-c", "user.name=Tester", "-c", "user.email=t@example.com", "commit", "-m", "first")
            runGit("clone", "source", "my copy")
            assertThat(runGit("-C", "my copy", "rev-parse", "HEAD")).isEqualTo(runGit("-C", "source", "rev-parse", "HEAD"))
            assertThat(runGit("-C", "my copy", "ls-files", "--stage")).isEqualTo(runGit("-C", "source", "ls-files", "--stage"))
            assertThat(runGit("-C", "my copy", "status", "--porcelain")).isEmpty()
            assertThat(root.resolve("my copy/a.txt").readText()).isEqualTo("hello\n")
            assertThat(root.resolve("my copy/.git/logs/HEAD").length()).isGreaterThan(0L)
        } finally {
            root.deleteRecursively()
        }
    }
}

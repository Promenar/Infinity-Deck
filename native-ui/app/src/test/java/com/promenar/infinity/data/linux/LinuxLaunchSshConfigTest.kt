package com.promenar.infinity.data.linux

import com.google.common.truth.Truth.assertThat
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.CopyOption
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.TimeUnit

class LinuxLaunchSshConfigTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun `首次发布用不覆盖移动并保留并发创建的配置`() {
        val root = temporary.newFolder()
        val scratch = temporary.newFolder()
        val main = File(root, "etc/ssh/ssh_config")
        val dropIn = File(root, "etc/ssh/ssh_config.d/99-infinity-tailnet.conf")
        val published = mutableListOf<Path>()
        val io = object : LinuxFileIo() {
            override fun move(source: Path, target: Path, vararg options: CopyOption) {
                assertThat(source.parent).isEqualTo(scratch.canonicalFile.toPath())
                assertThat(options.asList()).isEmpty()
                assertThat(Files.getPosixFilePermissions(source))
                    .isEqualTo(PosixFilePermissions.fromString("rw-r--r--"))
                published.add(target)
                if (target.fileName.toString() == dropIn.name) target.toFile().writeText("# 并发创建的配置\n")
                super.move(source, target, *options)
            }
        }

        LinuxLaunchSshConfig.install(root, scratch, io)

        assertThat(published.map { it.fileName.toString() }).containsExactly(main.name, dropIn.name).inOrder()
        assertThat(main.readText()).contains("Include /etc/ssh/ssh_config.d/*.conf")
        assertThat(dropIn.readText()).isEqualTo("# 并发创建的配置\n")
        assertThat(scratch.list()).isEmpty()
    }

    @Test fun `系统级 Include 在现有规则后生效并保留原配置和权限`() {
        val root = temporary.newFolder()
        val scratch = temporary.newFolder()
        val main = File(root, "etc/ssh/ssh_config")
        val original = """
            # 用户保留的 SSH 选项
            Host intranet
                ProxyCommand /usr/bin/custom-proxy %h %p
                Include /etc/ssh/ssh_config.d/*.conf
        """.trimIndent() + "\n"
        check(File(root, "etc/ssh").mkdirs())
        main.writeText(original)
        val permissions = java.nio.file.attribute.PosixFilePermissions.fromString("rw-r-----")
        Files.setPosixFilePermissions(main.toPath(), permissions)
        LinuxLaunchSshConfig.install(root, scratch)
        val installed = main.readText()
        assertThat(installed.substringAfter('\n')).isEqualTo(original + "\nMatch all\n    Include /etc/ssh/ssh_config.d/*.conf\n")
        assertThat(Files.getPosixFilePermissions(main.toPath())).isEqualTo(permissions)
        LinuxLaunchSshConfig.install(root, scratch)
        assertThat(main.readText()).isEqualTo(installed)
    }

    @Test fun `现有全局 Include 用户编辑过的 drop-in 和手工移除的 Include 都保留`() {
        val root = temporary.newFolder()
        val scratch = temporary.newFolder()
        val main = File(root, "etc/ssh/ssh_config")
        val dropIn = File(root, "etc/ssh/ssh_config.d/99-infinity-tailnet.conf")
        val preconfigured = "Include=\"/etc/ssh/ssh_config.d/*.conf\" # 系统已有配置\nHost *\n"
        check(File(root, "etc/ssh").mkdirs())
        main.writeText(preconfigured)
        LinuxLaunchSshConfig.install(root, scratch)
        assertThat(main.readText()).isEqualTo(preconfigured)
        val edited = dropIn.readText() + "    ConnectTimeout 10\n"
        dropIn.writeText(edited)
        LinuxLaunchSshConfig.install(root, scratch)
        assertThat(dropIn.readText()).isEqualTo(edited)
        main.writeText("Host *\n")
        LinuxLaunchSshConfig.install(root, scratch)
        assertThat(main.readText()).isEqualTo("Host *\n")
    }

    @Test fun `带符号链接的配置目录不会写到 rootfs 之外`() {
        val root = temporary.newFolder()
        val scratch = temporary.newFolder()
        val outside = temporary.newFolder()
        check(File(root, "etc").mkdir())
        Files.createSymbolicLink(File(root, "etc/ssh").toPath(), outside.toPath())
        LinuxLaunchSshConfig.installForLaunch(root, scratch)
        assertThat(outside.list()).isEmpty()
        assertThat(scratch.list()).isEmpty()
    }

    @Test fun `OpenSSH 只为匹配的实际主机选用受管 TCP 入口并保留显式代理`() {
        val ssh = File("/usr/bin/ssh")
        assumeTrue(ssh.canExecute())
        val root = temporary.newFolder()
        val scratch = temporary.newFolder()
        val main = File(root, "etc/ssh/ssh_config")
        check(File(root, "etc/ssh").mkdirs())
        main.writeText("""
            Host explicit
                HostName dev.private.test
                ProxyCommand /bin/false
            Host renamed
                HostName dev.private.test
        """.trimIndent() + "\n")
        LinuxLaunchSshConfig.install(root, scratch)
        val dropIn = File(root, "etc/ssh/ssh_config.d/99-infinity-tailnet.conf")
        val shim = File(root, "tailnet-connect")
        shim.writeText("#!/bin/sh\n[ \"\$1\" = --match ] && [ \"\$2\" = dev.private.test ]\n")
        check(shim.setExecutable(true))
        main.writeText(main.readText().replace("/etc/ssh/ssh_config.d", checkNotNull(dropIn.parent)))
        dropIn.writeText(dropIn.readText().replace("/run/infinity/bin/tailnet-connect", shim.path))

        fun proxy(host: String): String? {
            val process = ProcessBuilder(ssh.path, "-G", "-F", main.path, host).redirectErrorStream(true).start()
            try {
                check(process.waitFor(5, TimeUnit.SECONDS)) { "OpenSSH 配置解析超时" }
                val text = process.inputStream.bufferedReader().use { it.readText() }
                assertThat(process.exitValue()).isEqualTo(0)
                return text.lineSequence().firstOrNull { it.startsWith("proxycommand ") }
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
        }
        assertThat(proxy("renamed")).isEqualTo("proxycommand ${shim.path} %h %p")
        assertThat(proxy("explicit")).isEqualTo("proxycommand /bin/false")
        assertThat(proxy("public.example")).isNull()
        check(shim.setExecutable(false))
        assertThat(proxy("renamed")).isNull()
    }
}

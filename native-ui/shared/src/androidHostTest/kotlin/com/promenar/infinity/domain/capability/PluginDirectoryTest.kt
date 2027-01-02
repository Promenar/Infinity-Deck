package com.promenar.infinity.domain.capability

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PluginDirectoryTest {
    private val cert = "ab".repeat(32)
    private val digest = "0".repeat(64)
    private val directory = PluginDirectory(cert)

    private fun item(id: String, version: Int = 1, lab: Boolean = false): String {
        val prefix = if (lab) "pluginlab" else "plugin"
        val url = "https://github.com/Promenar/Infinity-Deck/releases/download/v$version/$id.apk"
        val location = if (lab) "" else ",\"url\":\"$url\""
        return """{
            "id":"$id","packageName":"com.promenar.infinity.$prefix.$id",
            "versionCode":$version,"versionName":"$version.0.0","minSdk":31,"abis":[],
            "minHostProtocol":1,"maxHostProtocol":1,"filename":"$id.apk",
            "certSha256":"$cert","sha256":"$digest","sizeBytes":2048$location
        }"""
    }

    private fun index(vararg entries: String, lab: Boolean = false): String {
        val channel = if (lab) "lab" else "release"
        return """{"schemaVersion":1,"channel":"$channel","plugins":[${entries.joinToString()}]}"""
    }

    @Test fun `同版本只允许原包单向迁往官网`() {
        val old = item("sample")
        val fresh = old.replace("https://github.com/Promenar/Infinity-Deck/releases/download/v1/sample.apk",
            pluginObjectUrl(digest, 0))
        directory.refresh(index(old))
        val restored = PluginDirectory(cert)
        restored.restoreHistory(directory.exportHistory())
        assertThrows<IllegalArgumentException> { restored.refresh(index(fresh.replace("2048", "2049"))) }
        restored.refresh(index(fresh))
        assertThrows<IllegalArgumentException> { restored.refresh(index(old)) }
    }

    @Test fun `官网分块入口只接受与整包摘要绑定的固定首块地址`() {
        val sha = "ba".repeat(32)
        val url = "https://infinityware.work/plugins/objects/$sha/0.bin"
        val row = item("sample").replace(digest, sha)
            .replace("https://github.com/Promenar/Infinity-Deck/releases/download/v1/sample.apk", url)
        val result = directory.refresh(index(row))
        assertThat(result.plugins.getValue("sample").url).isEqualTo(url)
        assertThat(PluginDirectory(cert).restoreHistory(directory.exportHistory()).plugins).isEqualTo(result.plugins)
        for (bad in listOf(
            url.replace("https:", "http:"), url.replace(".work/", ".work.invalid/"),
            url.replace(".work/", ".work:443/"), url.replace("://", "://user@"),
            url.replace(sha, sha.uppercase()), url.replace(sha, digest), url.replace(sha, "../$sha"),
            url.replace("0.bin", "1.bin"), url.replace("0.bin", "00.bin"), url.replace("/0.bin", "%2F0.bin"),
            "$url?x", "$url#tail", "$url/",
        )) {
            assertThrows<IllegalArgumentException> { PluginDirectory(cert).refresh(index(row.replace(url, bad))) }
        }
        assertThrows<IllegalArgumentException> { directory.refresh(index(item("sample"))) }
        assertThat(directory.snapshot).isSameInstanceAs(result)
    }

    @Test fun `新旧协议共存并保留签名长整型字节数和兼容范围`() {
        val legacy = item("old").replace("maxHostProtocol\":1", "maxHostProtocol\":3")
        val modern = item("new").replace("HostProtocol\":1", "HostProtocol\":2")
            .replace("2048", "4294967296")
        assertThrows<IllegalArgumentException> {
            PluginDirectory(cert).refresh(index(legacy.replace("2048", "4194305")))
        }
        val result = directory.refresh(index(legacy, modern))
        assertThat(result.plugins.getValue("new").minHostProtocol).isEqualTo(2)
        assertThat(result.plugins.getValue("new").sizeBytes).isEqualTo(4294967296L)
        assertThat(PluginDirectory(cert).restoreHistory(directory.exportHistory()).plugins).isEqualTo(result.plugins)
        for (bad in listOf(modern.replace("maxHostProtocol\":2", "maxHostProtocol\":3"),
            modern.replace("HostProtocol\":2", "HostProtocol\":3"))) {
            assertThrows<IllegalArgumentException> { PluginDirectory(cert).refresh(index(bad)) }
        }
    }

    @Test fun `签名目录支持未知插件名称与用途并拒绝不完整文案`() {
        val row = item("sheets").trimEnd().dropLast(1)
        val listing = row + ""","title":"电子表格","summary":"读写工作簿"}"""
        val entry = directory.refresh(index(listing)).plugins.getValue("sheets")
        assertThat(entry.title).isEqualTo("电子表格")
        assertThat(entry.summary).isEqualTo("读写工作簿")
        for (broken in listOf(listing.replace("读写工作簿", " "), row + ""","title":"标题"}""")) {
            assertThrows<IllegalArgumentException> { PluginDirectory(cert).refresh(index(broken)) }
        }
    }

    @Test fun `未预设的新插件可刷新并对比已安装版本`() {
        directory.refresh(index(item("office")))
        val source = index(item("office", 2), item("new_tool"), item("another"))
        val installed = mapOf("office" to 1L, "another" to 1L)
        val result = directory.refresh(source, installed)
        assertThat(result.added).containsExactly("new_tool", "another")
        assertThat(result.available).containsExactly("new_tool")
        assertThat(result.updates).containsExactly("office")
        assertThat(result.plugins.getValue("office").versionCode).isEqualTo(2L)
        assertThat(directory.refresh(source, installed).added).isEmpty()
    }

    @Test fun `同版替换或版本倒退拒绝整次变更且不污染最高版本`() {
        val office = item("office", 2)
        val prior = directory.refresh(index(office))
        val before = directory.exportHistory()
        for (invalid in listOf(
            item("office"), office.replace(digest, "1".repeat(64)),
            office.replace("2048", "2049"), office.replace("/v2/", "/other/"),
        )) {
            assertThrows<IllegalArgumentException> { directory.refresh(index(item("new_tool", 3), invalid)) }
            assertThat(directory.snapshot).isSameInstanceAs(prior)
            assertThat(directory.exportHistory()).isEqualTo(before)
        }
        assertThrows<IllegalArgumentException> {
            directory.refresh(index(item("new_tool")), installed = mapOf("new_tool" to 2L))
        }
        assertThat(directory.refresh(index(item("new_tool"))).added).containsExactly("new_tool")
    }

    @Test fun `插件撤下重启后仍记住最高版本及同版内容`() {
        val office = item("office", 2)
        directory.refresh(index(office))
        directory.refresh(index(item("new_tool", 2)))
        val saved = directory.exportHistory()
        val fresh = PluginDirectory(cert)
        val restored = fresh.restoreHistory(saved, mapOf("new_tool" to 1L))
        assertThat(restored.plugins.keys).containsExactly("new_tool")
        assertThat(restored.updates).containsExactly("new_tool")
        assertThat(restored.added).isEmpty()
        assertThrows<IllegalArgumentException> { fresh.refresh(index(item("office"))) }
        assertThrows<IllegalArgumentException> { fresh.refresh(index(office.replace(digest, "1".repeat(64)))) }
        assertThat(fresh.refresh(index(office)).plugins.keys).containsExactly("office")
        assertThrows<IllegalArgumentException> { fresh.restoreHistory(saved) }
        assertThrows<IllegalArgumentException> { PluginDirectory(cert, lab = true).restoreHistory(saved) }
        assertThrows<IllegalArgumentException> { PluginDirectory("2".repeat(64)).restoreHistory(saved) }
        assertThrows<IllegalArgumentException> { PluginDirectory(cert).restoreHistory(index(office)) }
    }

    @Test fun `实验源必须显式启用且与正式目录隔离`() {
        val runtime = item("runtime", lab = true).replace("[]", """["arm64-v8a"]""")
        val local = index(runtime, lab = true)
        val lab = PluginDirectory(cert.uppercase(), lab = true)
        assertThat(lab.refresh(local).plugins.getValue("runtime").url).isNull()
        assertThrows<IllegalArgumentException> { directory.refresh(local) }
        assertThrows<IllegalArgumentException> { lab.refresh(index(item("office"))) }
        assertThrows<IllegalArgumentException> { lab.refresh(local.replace("2048", """2048,"url":null""")) }
        assertThrows<IllegalArgumentException> { lab.refresh(local.replace(".pluginlab.", ".plugin.")) }
        assertThrows<IllegalArgumentException> { lab.refresh(local.replace("""["arm64-v8a"]""", "[]")) }
    }

    @Test fun `拒绝伪造证书越界链接重复字段和不兼容声明`() {
        val plugin = item("office")
        val valid = index(plugin)
        val prior = directory.refresh(index(item("stable")))
        for (invalid in listOf(
            index(plugin, plugin), index(item("new_tool"), item("more").replace("more.apk", "new_tool.apk")),
            valid.replace(cert, "f".repeat(64)), valid.replace(digest, "x".repeat(64)),
            valid.replace("github.com", "github.com.example"), valid.replace("/v1/", "/../"),
            valid.replace("/v1/", "/"), valid.replace("/v1/", "/v1/extra/"),
            valid.replace("/v1/", "/v1%2Fextra/"), valid.replace("/office.apk", "/bogus.apk"),
            valid.replace("office.apk", "debug.apk"), valid.replace(".plugin.", ".pluginlab."),
            valid.replace("2048", """1,"sizeBytes":2048"""), valid.replace("2048", "\"2048\""),
            valid.replace("2048", "1.0"), valid.replace("2048", "-1"),
            valid.replace("31", "32"), valid.replace("[]", """["arm64-v8a"]"""),
            valid.replace("minHostProtocol\":1", "minHostProtocol\":2"),
            valid.replace("schemaVersion\":1", "schemaVersion\":true"),
            valid.replace("2048", """2048,"extra":true"""), index(item("Invalid")),
            valid.replace("office", "x.y"), valid.dropLast(1),
        )) {
            assertThrows<IllegalArgumentException> { directory.refresh(invalid) }
            assertThat(directory.snapshot).isSameInstanceAs(prior)
        }
    }
}

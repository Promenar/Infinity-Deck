package com.promenar.infinity.domain.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ResourceIdentityContractsTest {
    private val codec: ResourceUriCodec = DefaultResourceUriCodec

    @Test fun `根 URI 和逐段编码可往返`() {
        val identity = ResourceIdentity(ResourceScheme.PROJECT, ResourceId("project_1"))
        assertEquals("infinity://project/project_1/", codec.format(ResourceUri(identity, ResourceRelativePath.ROOT)))
        val path = ResourceRelativePath.fromDisplayPath("/资料/ a+?#%/😀/~_.-")
        val wire = "infinity://project/project_1/%E8%B5%84%E6%96%99/%20a%2B%3F%23%25/%F0%9F%98%80/~_.-"
        assertEquals(wire, codec.format(ResourceUri(identity, path)))
        assertEquals(path, codec.parse(wire).path)
        assertEquals("/%2e%2e", codec.parse("infinity://project/project_1/%252e%252e").path.displayPath)
    }

    @Test fun `拒绝非规范和非法路径`() {
        val root = "infinity://phone/phone/"
        val invalid = listOf(
            "infinity://phone/phone", "infinity://invalid/phone/", "infinity://phone:88/phone/",
            "infinity://user@phone/phone/", "infinity://PHONE/phone/", "infinity://phone/PHONE/",
        ) + listOf("a/", "/a", "a//b", ".", "..", "%2E%2E", "%2F", "%00", "%41", "%7e", "%", "%G0",
            "%C0%AF", "%ED%A0%80", "原文", "a?x", "a#x").map { root + it }
        invalid.forEach { wire ->
            assertEquals(ResourceUriErrorCode.INVALID_URI, assertThrows(ResourceUriException::class.java) {
                codec.parse(wire)
            }.code)
        }
    }

    @Test fun `资源 ID 严格限制格式与长度`() {
        ResourceId("a".repeat(128))
        listOf("", "-", "A", "a/b", "a".repeat(129)).forEach {
            assertThrows(ResourceUriException::class.java) { ResourceId(it) }
        }
        assertNotEquals(ResourceId("a"), ResourceId("a_"))
    }
}

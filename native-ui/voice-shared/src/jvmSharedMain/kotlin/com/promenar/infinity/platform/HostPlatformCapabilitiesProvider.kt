package com.promenar.infinity.platform

/**
 * Infinity Voice 宿主默认能力自动发现提供器：
 * 确保在未经过运行时工厂初始化的预览或宿主测试环境中，
 * `:core-design` 读取 `PlatformCapabilitiesRegistry.current()` 仍返回 Voice 能力集。
 */
public class HostPlatformCapabilitiesProvider : PlatformCapabilitiesProvider {
    override fun capabilities(): PlatformCapabilities = voicePlatformCapabilities()
}

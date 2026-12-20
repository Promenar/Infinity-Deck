package com.promenar.infinity.platform

/**
 * Infinity Deck 宿主默认能力自动发现提供器：
 * 确保在不经过 `InfinityApplication.onCreate` 的预览 / Layoutlib 截图测试环境中，
 * `:core-design` 读取 `PlatformCapabilitiesRegistry.current()` 仍与 Deck 平台能力完全一致。
 */
class HostPlatformCapabilitiesProvider : PlatformCapabilitiesProvider {
    override fun capabilities(): PlatformCapabilities = defaultPlatformCapabilities()
}

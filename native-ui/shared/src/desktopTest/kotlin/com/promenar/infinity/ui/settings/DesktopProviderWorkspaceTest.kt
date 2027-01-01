package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.ModelPricingSource
import org.junit.jupiter.api.Test

class DesktopProviderWorkspaceTest {
    private val index = ProviderPage.Directory
    private val first = ProviderPage.Models("one")
    private val second = ProviderPage.Models("two")

    @Test
    fun `进入宽窗只为目录选择首家且缩窄时保持详情`() {
        assertThat(index.withDefault(false, "one")).isEqualTo(index)
        assertThat(index.withDefault(true, null)).isEqualTo(index)
        val expanded = index.withDefault(true, "one")
        assertThat(expanded).isEqualTo(first)
        assertThat(expanded.withDefault(false, "one")).isEqualTo(first)
        assertThat(second.withDefault(true, "one")).isEqualTo(second)
        assertThat(ProviderPage.Local.withDefault(true, "one")).isEqualTo(ProviderPage.Local)
    }

    @Test
    fun `从目录和模型编辑提供商时返回对应层级`() {
        assertThat(index.edit("one", split = false).back).isEqualTo(index)
        assertThat(first.edit("one", split = false).back).isEqualTo(first)
        assertThat(first.edit("two", split = true).back).isEqualTo(second)
        assertThat(first.edit(null, split = true).back).isEqualTo(first)
        assertThat(ProviderPage.Local.edit(null, split = true).back).isEqualTo(ProviderPage.Local)
        assertThat(first.edit("two", split = true, supported = false).back).isEqualTo(first)
    }

    @Test
    fun `编辑表单之间切换不叠层且状态键不依赖名称或路由转义`() {
        val form = first.edit(null, split = true)
        val other = form.edit("two", split = true)
        assertThat(other.back).isEqualTo(second)
        assertThat(other.storageKey).isNotEqualTo(second.storageKey)
        listOf(index, first, form, other, ProviderPage.Local, ProviderPage.Models("local/a%20b:中")).forEach {
            assertThat(ProviderPage.restore(it.save())).isEqualTo(it)
        }
    }

    @Test
    fun `跨对象同步各自防重且移除后重新创建`() {
        val requests = ProviderSyncRequests()
        val first = requests.forProvider("one")
        assertThat(first.gate.tryAcquire()).isTrue()
        assertThat(requests.forProvider("one").gate.tryAcquire()).isFalse()
        assertThat(requests.forProvider("two").gate.tryAcquire()).isTrue()
        requests.remove("one")
        assertThat(requests.forProvider("one").gate.tryAcquire()).isTrue()
        assertThat(requests.forProvider("two").gate.tryAcquire()).isFalse()
    }

    @Test
    fun `价格查询忽略展示名变化且按来源和自定义价格失效`() {
        val model = ModelInfo("示例", "one", "", true, remoteModelId = "mock-model")
        val lookup = EditorPricingKey(model)
        assertThat(EditorPricingKey(model.copy(name = "新名称"))).isEqualTo(lookup)
        assertThat(EditorPricingKey(model.copy(sourceProviderId = "two"))).isNotEqualTo(lookup)
        assertThat(EditorPricingKey(model.copy(remoteModelId = "next"))).isNotEqualTo(lookup)
        val custom = EditorPricingKey(model.copy(customPricing = ModelPricing(1.0, 2.0)))
        assertThat(custom).isNotEqualTo(lookup)
        assertThat(custom.resolve()?.source).isEqualTo(ModelPricingSource.USER_CUSTOM)
    }

    @Test
    fun `详情退场保持原对象避免与目录同时使用同一个保存键`() {
        assertThat(index.duringExit(first)).isEqualTo(first)
        assertThat(second.duringExit(first)).isEqualTo(second)
        assertThat(index.duringExit(ProviderPage.Local)).isEqualTo(ProviderPage.Local)
        assertThat(index.duringExit(first.edit("one", false)).storageKey).isNotEqualTo(index.storageKey)
    }

    @Test
    fun `模型被移除后不让退场页的回调覆盖当前选择`() {
        assertThat(first.afterRemoval("one", "two", true)).isEqualTo(second)
        assertThat(first.afterRemoval("one", "two", false)).isEqualTo(index)
        assertThat(second.afterRemoval("one", "two", true)).isEqualTo(second)
        assertThat(ProviderPage.Local.afterRemoval("one", "two", true)).isEqualTo(ProviderPage.Local)
        assertThat(first.edit(null, true).afterRemoval("one", null, true)).isEqualTo(index.edit(null, true))
    }
}

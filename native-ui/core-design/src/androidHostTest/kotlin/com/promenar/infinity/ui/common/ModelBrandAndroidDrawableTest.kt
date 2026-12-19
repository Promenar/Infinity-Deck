package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.core.design.R
import org.junit.Test

class ModelBrandAndroidDrawableTest {

    @Test
    fun `Android 品牌矢量资源完整映射且区分多色与单色品牌`() {
        assertThat(localBrandDrawableRes("google", "gemini-3.5-pro")).isEqualTo(R.drawable.ic_provider_gemini)
        assertThat(localBrandDrawableRes("google", "gemma-4-31b-it")).isEqualTo(R.drawable.ic_provider_google)
        assertThat(localBrandDrawableRes("ai21", "jamba-large")).isEqualTo(R.drawable.ic_provider_ai21)
        assertThat(localBrandDrawableRes("perplexity", "sonar-pro")).isEqualTo(R.drawable.ic_provider_perplexity)
        assertThat(localBrandDrawableRes("sensenova", "sensenova-v6")).isEqualTo(R.drawable.ic_provider_sensenova)

        assertThat(isMulticolorBrandDrawable(R.drawable.ic_provider_gemini)).isTrue()
        assertThat(isMulticolorBrandDrawable(R.drawable.ic_provider_sensenova)).isTrue()
        assertThat(isMulticolorBrandDrawable(R.drawable.ic_provider_google)).isFalse()
        assertThat(isMulticolorBrandDrawable(R.drawable.ic_provider_openai)).isFalse()
    }
}

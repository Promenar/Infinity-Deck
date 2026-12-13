package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPricingEditorFormatTest {

    @Test
    fun `formatUsdInput uses plain decimal without scientific notation`() {
        assertEquals("0.0024", formatUsdInput(0.0024))
        assertEquals("0.75", formatUsdInput(0.75))
        assertEquals("0", formatUsdInput(0.0))
        assertEquals("", formatUsdInput(null))
        assertEquals("", formatUsdInput(-1.0))
        assertEquals("", formatUsdInput(Double.NaN))
    }

    @Test
    fun `formatUsdPerMillion handles valid and absent prices`() {
        assertEquals("$0.75", formatUsdPerMillion(0.75))
        assertEquals("$0.0024", formatUsdPerMillion(0.0024))
        assertEquals("$0", formatUsdPerMillion(0.0))
        assertEquals("—", formatUsdPerMillion(null))
    }

    @Test
    fun `formatUsdCostCompact adapts precision across ranges`() {
        assertEquals("$0.00", formatUsdCostCompact(0.0))
        assertEquals("<$0.0001", formatUsdCostCompact(0.00004))
        assertEquals("$0.0402", formatUsdCostCompact(0.0402))
        assertEquals("$1.67", formatUsdCostCompact(1.674))
        assertEquals("$12.48", formatUsdCostCompact(12.48))
    }

    @Test
    fun `price parsers validate required and optional non-negative decimals`() {
        assertEquals(0.12 to true, parseRequiredNonNegativePrice(" 0.12 "))
        assertEquals(0.0 to true, parseRequiredNonNegativePrice("0"))
        assertFalse(parseRequiredNonNegativePrice("").second)
        assertFalse(parseRequiredNonNegativePrice("-0.1").second)
        assertFalse(parseRequiredNonNegativePrice("abc").second)

        val (blankVal, blankOk) = parseOptionalNonNegativePrice("   ")
        assertNull(blankVal)
        assertTrue(blankOk)
        assertEquals(0.0024 to true, parseOptionalNonNegativePrice("0.0024"))
        assertFalse(parseOptionalNonNegativePrice("-1").second)
        assertFalse(parseOptionalNonNegativePrice("NaN").second)
    }

    @Test
    fun `providerBrandHint prefers explicit provider brand over anthropic compatible protocol`() {
        val miniMax = ProviderUsageInfo(
            providerId = "p-mm",
            providerName = "MiniMax",
            protocolType = ProtocolType.Anthropic_Messages,
            isDeletedProvider = false,
            isUnattributed = false,
            inputTokens = 100,
            outputTokens = 50,
            costUSD = 0.1,
            modelCount = 1,
            pricedModelCount = 1,
            unpricedModelCount = 0,
            cache = CacheUsageAggregate(),
            cacheDiscountMissing = false,
        )
        assertEquals("MiniMax", providerBrandHint(miniMax))

        val genericAnthropic = miniMax.copy(providerName = "我的代理")
        assertEquals("claude", providerBrandHint(genericAnthropic))

        val unattributed = miniMax.copy(providerId = UNATTRIBUTED_PROVIDER_ID, isUnattributed = true)
        assertNull(providerBrandHint(unattributed))
    }
}

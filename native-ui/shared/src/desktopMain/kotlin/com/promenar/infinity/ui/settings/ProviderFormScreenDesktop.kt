package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.provider_badge_free_daily
import com.promenar.infinity.resources.provider_badge_free_models
import com.promenar.infinity.resources.provider_badge_free_tier
import com.promenar.infinity.resources.provider_badge_free_trial
import com.promenar.infinity.resources.provider_badge_one_click
import com.promenar.infinity.resources.provider_badge_payg
import com.promenar.infinity.resources.provider_badge_starter_credit
import org.jetbrains.compose.resources.StringResource

actual enum class ProviderPresetBadge(
    actual val labelResource: StringResource,
    actual val tone: ProviderBadgeTone,
) {
    ONE_CLICK_OAUTH(Res.string.provider_badge_one_click, ProviderBadgeTone.PRIMARY),
    FREE_MODELS(Res.string.provider_badge_free_models, ProviderBadgeTone.SUCCESS),
    FREE_TIER(Res.string.provider_badge_free_tier, ProviderBadgeTone.SUCCESS),
    FREE_DAILY(Res.string.provider_badge_free_daily, ProviderBadgeTone.SUCCESS),
    NEW_USER_TRIAL(Res.string.provider_badge_free_trial, ProviderBadgeTone.SUCCESS),
    STARTER_CREDIT(Res.string.provider_badge_starter_credit, ProviderBadgeTone.SUCCESS),
    DIRECT_PAYG(Res.string.provider_badge_payg, ProviderBadgeTone.NEUTRAL),
}

@Composable
internal actual fun DefaultProviderFormApiSourceSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
) = Unit

@Composable
internal actual fun DefaultProviderFormTailnetPeerSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
    initialPeerPickerOpen: Boolean,
) = Unit

@Composable
internal actual fun DefaultProviderFormAddressHintSection(
    state: ProviderFormUiState,
    actions: ProviderFormActions,
) = Unit

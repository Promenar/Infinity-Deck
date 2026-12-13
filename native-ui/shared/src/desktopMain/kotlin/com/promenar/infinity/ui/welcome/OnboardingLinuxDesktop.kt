package com.promenar.infinity.ui.welcome

import androidx.compose.runtime.Composable

@Composable
internal actual fun DefaultOnboardingLinuxStepSlot(
    linux: OnboardingLinuxSummary,
    actions: OnboardingActions,
) = Unit

@Composable
internal actual fun DefaultOnboardingLinuxSheetSlot(
    linux: OnboardingLinuxSummary,
    actions: OnboardingActions,
    onDismiss: () -> Unit,
) = Unit

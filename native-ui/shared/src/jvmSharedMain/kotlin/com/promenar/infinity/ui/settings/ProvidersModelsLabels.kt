package com.promenar.infinity.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.promenar.infinity.data.local.ProviderConnectionOutcome
import com.promenar.infinity.data.local.ProviderConnectionRecord
import com.promenar.infinity.data.remote.provider.ProviderConnectionProbeFailure
import com.promenar.infinity.platform.LocalAppLocale
import com.promenar.infinity.platform.rememberPlatformSystemLocale
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.provider_connection_failed
import com.promenar.infinity.resources.provider_connection_failed_auth
import com.promenar.infinity.resources.provider_connection_failed_endpoint
import com.promenar.infinity.resources.provider_connection_failed_key_missing
import com.promenar.infinity.resources.provider_connection_failed_network
import com.promenar.infinity.resources.provider_connection_ok
import com.promenar.infinity.resources.provider_connection_untestable
import com.promenar.infinity.resources.relative_time_days
import com.promenar.infinity.resources.relative_time_hours
import com.promenar.infinity.resources.relative_time_just_now
import com.promenar.infinity.resources.relative_time_minutes
import com.promenar.infinity.ui.common.InfinityStatusKind
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 根据应用语言覆写解析当前展示区域；未覆写（`system`）时回退至平台界面区域（Android 遵循 Configuration 与多语言预览）。 */
@Composable
internal fun rememberAppDisplayLocale(): Locale {
    val tag = LocalAppLocale.current
    val systemLocale = rememberPlatformSystemLocale()
    return remember(tag, systemLocale) {
        when {
            tag == "system" || tag.isBlank() -> systemLocale
            tag == "zh" -> Locale.forLanguageTag("zh-CN")
            else -> Locale.forLanguageTag(tag).takeUnless { it.language.isBlank() } ?: systemLocale
        }
    }
}

/** 当前时间，每分钟刷新一次，让“N 分钟前”随时间推进。 */
@Composable
internal fun rememberMinuteClock(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
internal fun relativeTimeLabel(thenMillis: Long, nowMillis: Long): String =
    when (val bucket = relativeTimeBucket(thenMillis, nowMillis)) {
        RelativeTimeBucket.JustNow -> stringResource(Res.string.relative_time_just_now)
        is RelativeTimeBucket.Minutes -> pluralStringResource(Res.plurals.relative_time_minutes, bucket.value, bucket.value)
        is RelativeTimeBucket.Hours -> pluralStringResource(Res.plurals.relative_time_hours, bucket.value, bucket.value)
        is RelativeTimeBucket.Days -> pluralStringResource(Res.plurals.relative_time_days, bucket.value, bucket.value)
        is RelativeTimeBucket.Date -> {
            val locale = rememberAppDisplayLocale()
            DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(bucket.epochMillis))
        }
    }

/** 连接测试记录的语义色。 */
internal fun ProviderConnectionRecord.statusKind(): InfinityStatusKind = when (outcome) {
    ProviderConnectionOutcome.SUCCESS -> InfinityStatusKind.Success
    ProviderConnectionOutcome.UNSUPPORTED -> InfinityStatusKind.Info
    ProviderConnectionOutcome.FAILED -> InfinityStatusKind.Error
}

/** 连接测试结果的短文案（列表行用），如“连接正常”“密钥无效”。 */
@Composable
internal fun ProviderConnectionRecord.outcomeLabel(): String = when (outcome) {
    ProviderConnectionOutcome.SUCCESS -> stringResource(Res.string.provider_connection_ok)
    ProviderConnectionOutcome.UNSUPPORTED -> stringResource(Res.string.provider_connection_untestable)
    ProviderConnectionOutcome.FAILED -> when (failure) {
        ProviderConnectionProbeFailure.CREDENTIALS_MISSING -> stringResource(Res.string.provider_connection_failed_key_missing)
        ProviderConnectionProbeFailure.CREDENTIALS_INVALID,
        ProviderConnectionProbeFailure.AUTHENTICATION_REJECTED,
        -> stringResource(Res.string.provider_connection_failed_auth)
        ProviderConnectionProbeFailure.NETWORK_UNAVAILABLE -> stringResource(Res.string.provider_connection_failed_network)
        ProviderConnectionProbeFailure.ENDPOINT_INVALID -> stringResource(Res.string.provider_connection_failed_endpoint)
        ProviderConnectionProbeFailure.RESPONSE_INVALID, null -> stringResource(Res.string.provider_connection_failed)
    }
}

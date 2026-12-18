package com.promenar.infinity.onboarding

import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStoreFactory
import com.promenar.infinity.platform.LegacyContext
import com.promenar.infinity.platform.legacyPreferences
import com.promenar.infinity.platform.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OnboardingStep {
    LANGUAGE,
    LINUX,
    PROVIDER,
    MODEL,
    AGENT,
    FIRST_CHAT,
    RECORDING_SETUP,
    COMPLETED,
}

data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.LANGUAGE,
    val languageCode: String? = null,
    val providerId: String? = null,
    val modelId: String? = null,
    val agentId: String? = null,
    val sessionId: String? = null,
)

/** 只有侧载渠道的 Linux 运行时可用且主 ABI 为 arm64 时，引导才提供 Linux 安装步骤。 */
fun onboardingOffersLinux(linuxRuntimeAvailable: Boolean, primaryAbi: String?): Boolean =
    linuxRuntimeAvailable && primaryAbi == LINUX_SUPPORTED_ABI

private const val LINUX_SUPPORTED_ABI = "arm64-v8a"

/**
 * 首次引导的持久检查点。交互事件按当前步骤推进，启动时根据恢复回执与数据库事实结算。
 *
 * [linuxOffered] 决定语言之后是否经过 Linux 步骤；当前版本不提供 Linux 时，
 * 停在 Linux 检查点的旧状态恢复为连接提供商。
 */
class OnboardingStateStore private constructor(
    private val preferences: KeyValueStore,
    private val legacyPreferences: KeyValueStore?,
    val linuxOffered: Boolean,
) {
    constructor(context: LegacyContext, linuxOffered: Boolean = false) : this(legacyPreferences(context), linuxOffered)

    constructor(stores: KeyValueStoreFactory, linuxOffered: Boolean = false) : this(
        preferences = stores.open(PREFERENCES_NAME),
        legacyPreferences = stores.open(LEGACY_PREFERENCES_NAME),
        linuxOffered = linuxOffered,
    )

    private val lock = Any()
    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    fun selectLanguage(languageCode: String): Boolean {
        if (languageCode !in SUPPORTED_LANGUAGES) return false
        return transition(OnboardingStep.LANGUAGE) { current ->
            current.copy(
                step = if (linuxOffered) OnboardingStep.LINUX else OnboardingStep.PROVIDER,
                languageCode = languageCode,
            )
        }
    }

    /** 开始后台安装或选择跳过都完成 Linux 步骤；安装进度由 Linux 运行时自身维护。 */
    fun completeLinuxStep(): Boolean = transition(OnboardingStep.LINUX) { current ->
        current.copy(step = OnboardingStep.PROVIDER)
    }

    /** 提供商已经过一次探测并保存成功，直接进入选模型，不再要求单独的验证连接步骤。 */
    fun recordProviderConnected(providerId: String): Boolean {
        if (providerId.isBlank()) return false
        return transition(OnboardingStep.PROVIDER) { current ->
            current.copy(step = OnboardingStep.MODEL, providerId = providerId)
        }
    }

    fun selectModel(modelId: String?): Boolean {
        val normalized = modelId?.trim()?.takeIf(String::isNotEmpty) ?: return false
        return transition(OnboardingStep.MODEL) { current ->
            current.copy(step = OnboardingStep.AGENT, modelId = normalized)
        }
    }

    /** 返回连接提供商时保留已保存的提供商 ID，重新连接会更新同一个提供商。 */
    fun returnToProvider(): Boolean = transition(OnboardingStep.MODEL) { current ->
        current.copy(step = OnboardingStep.PROVIDER, modelId = null)
    }

    fun returnToModel(): Boolean = transition(OnboardingStep.AGENT) { current ->
        current.copy(step = OnboardingStep.MODEL, modelId = null)
    }

    fun recordAgentCreated(agentId: String, sessionId: String): Boolean {
        if (agentId.isBlank() || sessionId.isBlank()) return false
        return transition(OnboardingStep.AGENT) { current ->
            if (current.modelId.isNullOrBlank()) return@transition null
            current.copy(
                step = OnboardingStep.FIRST_CHAT,
                agentId = agentId,
                sessionId = sessionId,
            )
        }
    }

    fun recordFirstChatResult(sessionId: String, assistantSucceeded: Boolean): Boolean {
        if (!assistantSucceeded || sessionId.isBlank()) return false
        return transition(OnboardingStep.FIRST_CHAT) { current ->
            current.copy(step = OnboardingStep.RECORDING_SETUP)
        }
    }

    fun skipToCompleted(): Boolean = synchronized(lock) {
        val current = _state.value
        when (current.step) {
            OnboardingStep.AGENT, OnboardingStep.FIRST_CHAT -> completeAndClearCheckpoints(current)
            else -> false
        }
    }

    internal fun completeStaleFirstChat(): Boolean = synchronized(lock) {
        val current = _state.value
        current.step == OnboardingStep.FIRST_CHAT && completeAndClearCheckpoints(current)
    }

    fun completeRecordingSetup(): Boolean {
        val completed = transition(OnboardingStep.RECORDING_SETUP) { it.copy(step = OnboardingStep.COMPLETED) }
        if (completed) legacyPreferences?.edit()?.putBoolean(LEGACY_COMPLETED_KEY, true)?.commit()
        return completed
    }

    /** 向导发起、已暂存待重启提交的备份恢复事务号；没有则为 null。 */
    val stagedRestoreTxId: String?
        get() = preferences.getString(KEY_RESTORE_TX, null)

    /**
     * 记下从向导发起并已暂存的备份恢复。只在引导尚未完成时接受；
     * 写入失败时调用方应放弃本次恢复，避免提交后仍回到向导。
     */
    fun recordRestoreStaged(txId: String): Boolean = synchronized(lock) {
        if (txId.isBlank() || _state.value.step == OnboardingStep.COMPLETED) return@synchronized false
        preferences.edit().putString(KEY_RESTORE_TX, txId).commit()
    }

    /** 暂存的恢复已被丢弃（取消或清理），撤销标记。 */
    fun clearRestoreStaged(): Boolean = synchronized(lock) {
        preferences.getString(KEY_RESTORE_TX, null) == null || preferences.edit().remove(KEY_RESTORE_TX).commit()
    }

    /**
     * 启动期备份恢复收敛后调用。[committed] 表示已有恢复提交凭证，此时完成引导并保留语言检查点。
     * 恢复未提交时仅撤销暂存标记。返回引导是否因此完成。
     */
    fun settleRestore(committed: Boolean): Boolean = synchronized(lock) {
        val current = _state.value
        if (!committed || current.step == OnboardingStep.COMPLETED) {
            clearRestoreStaged()
            return@synchronized false
        }
        completeAndClearCheckpoints(current)
    }

    fun settleRealtimeSync(): Boolean = synchronized(lock) {
        val current = _state.value
        current.step != OnboardingStep.COMPLETED && completeAndClearCheckpoints(current)
    }

    /** 重新从持久化存储同步当前引导状态（供 Activity 重建或外部重置偏好后对齐内存态）。 */
    fun reloadFromPersistence(): OnboardingState = synchronized(lock) {
        loadInitialState().also { _state.value = it }
    }

    private fun completeAndClearCheckpoints(current: OnboardingState): Boolean {
        val completed = OnboardingState(step = OnboardingStep.COMPLETED, languageCode = current.languageCode)
        val editor = preferences.edit()
        editor.writeState(completed)
        if (!editor.remove(KEY_RESTORE_TX).commit()) return false
        _state.value = completed
        legacyPreferences?.edit()?.putBoolean(LEGACY_COMPLETED_KEY, true)?.commit()
        return true
    }

    private fun transition(
        expected: OnboardingStep,
        transform: (OnboardingState) -> OnboardingState?,
    ): Boolean = synchronized(lock) {
        val current = _state.value
        if (current.step != expected) return@synchronized false
        val updated = transform(current) ?: return@synchronized false
        if (!persist(updated)) return@synchronized false
        _state.value = updated
        true
    }

    private fun loadInitialState(): OnboardingState {
        val persistedStep = preferences.getString(KEY_STEP, null)
        if (persistedStep == null && legacyPreferences?.getBoolean(LEGACY_COMPLETED_KEY, false) == true) {
            return OnboardingState(step = OnboardingStep.COMPLETED).also(::persist)
        }
        return OnboardingState(
            step = restoreStep(persistedStep),
            languageCode = preferences.getString(KEY_LANGUAGE, null),
            providerId = preferences.getString(KEY_PROVIDER, null),
            modelId = preferences.getString(KEY_MODEL, null),
            agentId = preferences.getString(KEY_AGENT, null),
            sessionId = preferences.getString(KEY_SESSION, null),
        )
    }

    private fun restoreStep(serialized: String?): OnboardingStep {
        val step = when (serialized) {
            null -> OnboardingStep.LANGUAGE
            // 旧版本的“验证连接”检查点合并进连接提供商，保留的 provider_id 用于更新同一个提供商。
            LEGACY_CONNECTION_STEP -> OnboardingStep.PROVIDER
            else -> OnboardingStep.entries.firstOrNull { it.name == serialized } ?: OnboardingStep.LANGUAGE
        }
        return if (step == OnboardingStep.LINUX && !linuxOffered) OnboardingStep.PROVIDER else step
    }

    private fun persist(state: OnboardingState): Boolean = preferences.edit().apply { writeState(state) }.commit()

    private fun KeyValueEditor.writeState(state: OnboardingState) {
        putString(KEY_STEP, state.step.name)
        putNullable(KEY_LANGUAGE, state.languageCode)
        putNullable(KEY_PROVIDER, state.providerId)
        putNullable(KEY_MODEL, state.modelId)
        putNullable(KEY_AGENT, state.agentId)
        putNullable(KEY_SESSION, state.sessionId)
    }

    private fun KeyValueEditor.putNullable(key: String, value: String?) {
        if (value == null) remove(key) else putString(key, value)
    }

    companion object {
        const val PREFERENCES_NAME = "infinity_onboarding"
        private const val LEGACY_PREFERENCES_NAME = "infinity_prefs"
        private const val LEGACY_COMPLETED_KEY = "has_shown_welcome"
        private const val LEGACY_CONNECTION_STEP = "CONNECTION"
        private const val KEY_STEP = "step"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_PROVIDER = "provider_id"
        private const val KEY_MODEL = "model_id"
        private const val KEY_AGENT = "agent_id"
        private const val KEY_SESSION = "session_id"
        // 本文件不在备份偏好命名空间内，恢复事务不会改写这个标记。
        private const val KEY_RESTORE_TX = "restore_tx_id"
        private val SUPPORTED_LANGUAGES = setOf("en", "zh")
    }
}

package com.promenar.infinity.onboarding

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.CredentialUpdate
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.sync.realtime.MemoryRealtimeSecrets
import com.promenar.infinity.data.sync.realtime.PeerTrustState
import com.promenar.infinity.data.sync.realtime.store.SyncPairedPeerEntity
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.navigation.initialOnboardingDestination
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OnboardingRestoreSettlementTest {
    private lateinit var context: Context
    private lateinit var database: InfinityDatabase
    private lateinit var providers: ProviderManager
    private val persistedLanguages = mutableListOf<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        for (name in listOf(
            OnboardingStateStore.PREFERENCES_NAME, "infinity_prefs", "infinity_provider", "infinity_settings",
            "infinity_provider_status",
        )) {
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
        persistedLanguages.clear()
        database = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java).build()
        providers = ProviderManager.createForTest(context as Application, MemoryRealtimeSecrets())
    }

    @After
    fun tearDown() {
        providers.close()
        database.close()
    }

    private fun store(linuxOffered: Boolean = false) = OnboardingStateStore(context, linuxOffered)

    /** 启动期结算总是用新的 store 实例读取持久化状态，与进程重启后一致。 */
    private fun settleAfterRestart(committed: Boolean, linuxOffered: Boolean = false): Boolean =
        settleOnboardingRestore(store(linuxOffered), committed) { persistedLanguages += it; true }

    @Test
    fun `向导发起的恢复提交成功后引导记为完成并保留语言`() {
        val wizard = store()
        assertThat(wizard.selectLanguage("zh")).isTrue()
        assertThat(wizard.recordRestoreStaged("tx-1")).isTrue()
        assertThat(wizard.stagedRestoreTxId).isEqualTo("tx-1")

        assertThat(settleAfterRestart(committed = true)).isTrue()

        val restarted = store()
        assertThat(restarted.state.value.step).isEqualTo(OnboardingStep.COMPLETED)
        assertThat(restarted.state.value.languageCode).isEqualTo("zh")
        assertThat(restarted.stagedRestoreTxId).isNull()
        assertThat(initialOnboardingDestination(restarted.state.value.step)).isEqualTo(NavDestinations.MAIN_TAB_SCAFFOLD)
        // 备份带回的语言被向导里选的语言覆盖。
        assertThat(persistedLanguages).containsExactly("zh")
        assertThat(
            context.getSharedPreferences("infinity_prefs", Context.MODE_PRIVATE).getBoolean("has_shown_welcome", false),
        ).isTrue()
    }

    @Test
    fun `提交成功时清除向导里填过的提供商检查点`() {
        val wizard = store()
        assertThat(wizard.selectLanguage("en")).isTrue()
        assertThat(wizard.recordProviderConnected("provider")).isTrue()
        assertThat(wizard.returnToProvider()).isTrue()
        assertThat(wizard.recordRestoreStaged("tx-2")).isTrue()

        assertThat(settleAfterRestart(committed = true)).isTrue()

        val state = store().state.value
        assertThat(state.step).isEqualTo(OnboardingStep.COMPLETED)
        assertThat(state.languageCode).isEqualTo("en")
        assertThat(state.providerId).isNull()
        assertThat(state.modelId).isNull()
    }

    @Test
    fun `提交失败或回滚时引导保持原步骤且撤销标记`() {
        val wizard = store()
        assertThat(wizard.selectLanguage("zh")).isTrue()
        assertThat(wizard.recordProviderConnected("provider")).isTrue()
        assertThat(wizard.returnToProvider()).isTrue()
        assertThat(wizard.recordRestoreStaged("tx-3")).isTrue()

        assertThat(settleAfterRestart(committed = false)).isFalse()

        val restarted = store()
        assertThat(restarted.state.value.step).isEqualTo(OnboardingStep.PROVIDER)
        assertThat(restarted.state.value.providerId).isEqualTo("provider")
        assertThat(restarted.state.value.languageCode).isEqualTo("zh")
        assertThat(restarted.stagedRestoreTxId).isNull()
        assertThat(initialOnboardingDestination(restarted.state.value.step)).isEqualTo(NavDestinations.WELCOME)
        assertThat(persistedLanguages).isEmpty()
    }

    @Test
    fun `设置页或跨设备同步提交恢复后完成引导并保留备份语言`() {
        val wizard = store()
        assertThat(wizard.selectLanguage("zh")).isTrue()
        assertThat(wizard.recordProviderConnected("provider")).isTrue()
        assertThat(wizard.selectModel("model")).isTrue()
        assertThat(wizard.recordAgentCreated("agent", "session")).isTrue()

        assertThat(settleAfterRestart(committed = true)).isTrue()

        assertThat(store().state.value).isEqualTo(
            OnboardingState(step = OnboardingStep.COMPLETED, languageCode = "zh"),
        )
        assertThat(settleAfterRestart(committed = true)).isFalse()
        assertThat(
            context.getSharedPreferences("infinity_prefs", Context.MODE_PRIVATE).getBoolean("has_shown_welcome", false),
        ).isTrue()
        assertThat(persistedLanguages).isEmpty()
    }

    @Test
    fun `Linux步骤发起的恢复同样完成引导且不经过Linux安装`() {
        val wizard = store(linuxOffered = true)
        assertThat(wizard.selectLanguage("en")).isTrue()
        assertThat(wizard.state.value.step).isEqualTo(OnboardingStep.LINUX)
        assertThat(wizard.recordRestoreStaged("tx-4")).isTrue()

        // 应用启动时以默认参数构造 store；停在 Linux 的检查点也必须能结算。
        assertThat(settleAfterRestart(committed = true, linuxOffered = false)).isTrue()

        assertThat(store(linuxOffered = true).state.value.step).isEqualTo(OnboardingStep.COMPLETED)
    }

    @Test
    fun `引导已完成或事务号为空时拒绝记录标记且丢弃暂存会撤销标记`() {
        val wizard = store()
        assertThat(wizard.recordRestoreStaged(" ")).isFalse()
        assertThat(wizard.recordRestoreStaged("tx-5")).isTrue()
        assertThat(wizard.clearRestoreStaged()).isTrue()
        assertThat(wizard.stagedRestoreTxId).isNull()
        assertThat(wizard.clearRestoreStaged()).isTrue()

        assertThat(wizard.recordRestoreStaged("tx-6")).isTrue()
        assertThat(settleAfterRestart(committed = true)).isTrue()
        val completed = store()
        assertThat(completed.recordRestoreStaged("tx-7")).isFalse()
        assertThat(completed.stagedRestoreTxId).isNull()
    }

    @Test
    fun `结算对重复启动幂等`() {
        val wizard = store()
        assertThat(wizard.selectLanguage("zh")).isTrue()
        assertThat(wizard.recordRestoreStaged("tx-8")).isTrue()

        assertThat(settleAfterRestart(committed = true)).isTrue()
        assertThat(settleAfterRestart(committed = true)).isFalse()
        assertThat(settleAfterRestart(committed = false)).isFalse()

        assertThat(store().state.value.step).isEqualTo(OnboardingStep.COMPLETED)
        assertThat(persistedLanguages).containsExactly("zh")
    }

    @Test
    fun `首次对话缺少会话检查点时自动完成`() = runBlocking {
        seedFirstChat()
        context.getSharedPreferences(OnboardingStateStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().remove("session_id").commit()

        assertFirstChatHealed()
    }

    @Test
    fun `首次对话的智能体检查点为空白时自动完成`() = runBlocking {
        seedFirstChat()
        context.getSharedPreferences(OnboardingStateStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit().putString("agent_id", " ").commit()

        assertFirstChatHealed()
    }

    @Test
    fun `首次对话的原会话已删除时自动完成`() = runBlocking {
        seedFirstChat()
        database.sessionDao().deleteById("session")

        assertFirstChatHealed()
    }

    @Test
    fun `首次对话的原智能体已删除时自动完成`() = runBlocking {
        seedFirstChat()
        database.agentDao().deleteById("agent")

        assertFirstChatHealed()
    }

    @Test
    fun `库中其它会话已有成功回复时自动完成`() = runBlocking {
        seedFirstChat()
        database.sessionDao().insert(SessionEntity("other", "agent", createdAt = 1, updatedAt = 1))
        database.messageDao().insert(
            MessageEntity("reply", "other", "assistant", "回复", status = "success", createdAt = 2),
        )

        assertFirstChatHealed()
    }

    @Test
    fun `检查点存在且没有合格回复时保留首次对话`() = runBlocking {
        seedFirstChat()
        val reply = MessageEntity("reply", "session", "assistant", "回复", status = "success", createdAt = 2)
        database.messageDao().insert(reply.copy(id = "user", role = "user"))
        database.messageDao().insert(reply.copy(id = "pending", status = "pending"))
        database.messageDao().insert(reply.copy(id = "blank", content = " \t\n"))
        database.messageDao().insert(reply.copy(id = "error", isError = 1))
        val checkpoint = store().state.value

        assertThat(settleStaleOnboardingFirstChat(store(), database)).isFalse()

        assertThat(store().state.value).isEqualTo(checkpoint)
        assertThat(context.getSharedPreferences("infinity_prefs", Context.MODE_PRIVATE)
            .getBoolean("has_shown_welcome", false)).isFalse()
    }

    @Test
    fun `实时同步无已配对设备时已有本地业务数据也不结算`() = runBlocking {
        val wizard = providerStep()
        saveProvider(ProtocolType.OpenAI_ChatCompletions)
        database.agentDao().insert(AgentEntity("agent", "用户智能体", createdAt = 1))
        database.sessionDao().insert(SessionEntity("session", "agent", createdAt = 1, updatedAt = 1))

        assertThat(settleOnboardingFromRealtimeSync(wizard, database, providers)).isFalse()
        assertThat(wizard.state.value.step).isEqualTo(OnboardingStep.PROVIDER)
    }

    @Test
    fun `仅有有效或暂停对端及系统数据时不结算`() = runBlocking {
        val wizard = providerStep()
        saveProvider(ProtocolType.Local)
        providers.addModel(ModelInfo("未启用模型", "disabled-model", "", enabled = false))
        for (agentId in listOf("", " ", "system", "__system__", "__preset__")) {
            database.agentDao().insert(AgentEntity(agentId, "系统智能体", createdAt = 1))
        }
        val systemSessions = listOf(
            "__library__" to "__system__",
            "__internal__" to "agent",
            "system-session" to "system",
            "internal-agent-session" to "__system__",
        )
        for ((id, agentId) in systemSessions) {
            database.sessionDao().insert(SessionEntity(id, agentId, createdAt = 1, updatedAt = 1))
        }

        for (state in listOf(PeerTrustState.ACTIVE, PeerTrustState.PAUSED)) {
            savePeer(state)
            assertThat(settleOnboardingFromRealtimeSync(wizard, database, providers)).isFalse()
            assertThat(wizard.state.value.step).isEqualTo(OnboardingStep.PROVIDER)
        }
    }

    @Test
    fun `已配对且仅同步到提供商即可结算`() = runBlocking {
        saveProvider(ProtocolType.OpenAI_ChatCompletions)
        assertRealtimeSyncSettles(PeerTrustState.ACTIVE)
    }

    @Test
    fun `暂停对端且仅有已启用模型时可从存量数据结算`() = runBlocking {
        providers.addModel(ModelInfo("已启用模型", "enabled-model", "", enabled = true))
        assertRealtimeSyncSettles(PeerTrustState.PAUSED)
    }

    @Test
    fun `已配对且仅同步到用户智能体即可结算`() = runBlocking {
        database.agentDao().insert(AgentEntity("agent", "用户智能体", createdAt = 1))
        assertRealtimeSyncSettles(PeerTrustState.ACTIVE)
    }

    @Test
    fun `已配对且仅同步到用户会话即可结算`() = runBlocking {
        database.sessionDao().insert(SessionEntity("session", "agent", createdAt = 1, updatedAt = 1))
        assertRealtimeSyncSettles(PeerTrustState.ACTIVE)
    }

    @Test
    fun `已配对且仅同步到剧场房间即可结算`() = runBlocking {
        database.storyRoomDao().createRoom(
            SessionEntity("room", "__theater__", createdAt = 1, updatedAt = 1),
            StoryRoomEntity(
                sessionId = "room",
                playerSnapshotJson = "{}",
                perspectiveMode = "DIRECTOR",
                schedulingMode = "MANUAL",
                createdAt = 1,
                updatedAt = 1,
            ),
        )
        assertThat(database.sessionDao().getAll()).isEmpty()
        assertRealtimeSyncSettles(PeerTrustState.ACTIVE)
    }

    @Test
    fun `已撤销或未完成信任的对端即使有数据也不结算`() = runBlocking {
        val wizard = providerStep()
        saveProvider(ProtocolType.OpenAI_ChatCompletions)

        for (state in PeerTrustState.entries.filter { it !in setOf(PeerTrustState.ACTIVE, PeerTrustState.PAUSED) }) {
            savePeer(state)
            assertThat(settleOnboardingFromRealtimeSync(wizard, database, providers)).isFalse()
            assertThat(wizard.state.value.step).isEqualTo(OnboardingStep.PROVIDER)
        }
    }

    private fun saveProvider(protocol: ProtocolType) {
        providers.updateMainProvider(protocol, "https://provider.invalid", CredentialUpdate.Preserve, model = "")
    }

    private fun providerStep(): OnboardingStateStore = store().also {
        assertThat(it.selectLanguage("zh")).isTrue()
        assertThat(it.state.value.step).isEqualTo(OnboardingStep.PROVIDER)
    }

    private suspend fun savePeer(state: PeerTrustState) {
        database.realtimeSyncDao().putPairedPeer(
            SyncPairedPeerEntity(
                deviceId = "a".repeat(64),
                spkiSha256 = ByteArray(32),
                state = state.code,
                trustGeneration = 1,
                pairId = null,
                transcriptHash = null,
                pairExpiresAtMs = null,
                displayName = "测试对端",
                platform = "桌面",
                updatedAtMs = 1,
            ),
        )
    }

    private suspend fun assertRealtimeSyncSettles(state: PeerTrustState) {
        val wizard = providerStep()
        savePeer(state)

        assertThat(settleOnboardingFromRealtimeSync(wizard, database, providers)).isTrue()
        assertThat(wizard.state.value).isEqualTo(OnboardingState(step = OnboardingStep.COMPLETED, languageCode = "zh"))
        assertThat(settleOnboardingFromRealtimeSync(wizard, database, providers)).isFalse()
    }

    private suspend fun seedFirstChat() {
        val wizard = store()
        assertThat(wizard.selectLanguage("zh")).isTrue()
        assertThat(wizard.recordProviderConnected("provider")).isTrue()
        assertThat(wizard.selectModel("model")).isTrue()
        assertThat(wizard.recordAgentCreated("agent", "session")).isTrue()
        database.agentDao().insert(AgentEntity("agent", "智能体", createdAt = 1))
        database.sessionDao().insert(SessionEntity("session", "agent", createdAt = 1, updatedAt = 1))
    }

    private suspend fun assertFirstChatHealed() {
        assertThat(settleStaleOnboardingFirstChat(store(), database)).isTrue()
        assertThat(store().state.value).isEqualTo(
            OnboardingState(step = OnboardingStep.COMPLETED, languageCode = "zh"),
        )
        assertThat(context.getSharedPreferences("infinity_prefs", Context.MODE_PRIVATE)
            .getBoolean("has_shown_welcome", false)).isTrue()
    }
}

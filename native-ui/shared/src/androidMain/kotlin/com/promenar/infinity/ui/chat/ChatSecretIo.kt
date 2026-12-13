package com.promenar.infinity.ui.chat

import com.promenar.infinity.data.git.remote.GitCredentialStore
import com.promenar.infinity.domain.secret.PendingSecretInput
import com.promenar.infinity.domain.secret.SecretDestination
import com.promenar.infinity.domain.secret.SecretInputCoordinator
import com.promenar.infinity.domain.secret.SecretInputOutcome
import com.promenar.infinity.domain.secret.SecretInputRecord
import com.promenar.infinity.domain.secret.SecretOutputCard
import com.promenar.infinity.domain.secret.SecretOutputController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 提交后留在会话里的单行回执；不含值，只有去向与用户名。 */
data class SecretInputReceipt(
    val sessionId: String,
    val assistantMessageId: String,
    val toolCallId: String,
    val status: Status,
    val destinationLabel: String,
    val username: String? = null,
) {
    enum class Status { SAVED, CANCELLED, EXPIRED }
}

/** 正在提交或提交失败的输入卡；失败时卡片显示 [error] 并允许重试。 */
data class SecretInputSubmission(val toolCallId: String, val submitting: Boolean, val error: String? = null)

/** “保存为凭据…”可选的已有去向，只有标识与显示名。 */
data class SecretSaveTargets(
    val sshHosts: List<Target> = emptyList(),
    val providers: List<Target> = emptyList(),
    /** 已保存的 Git 凭据主机与用户名，用于预填。 */
    val gitHosts: List<Pair<String, String>> = emptyList(),
) {
    data class Target(val id: String, val label: String)
}

/**
 * 会话页的保密输入输出接线：观察当前会话的待输入请求与输出卡，转发提交、取消、显示、另存与销毁。
 * 值只经过函数参数与返回值，不进入任何 StateFlow；提交与取用后的数组在这里兜底清零。
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class ChatSecretIo(
    private val scope: CoroutineScope,
    sessionId: StateFlow<String?>,
    private val coordinator: SecretInputCoordinator,
    private val controller: SecretOutputController,
    private val gitCredentials: () -> GitCredentialStore,
    private val saveTargetsLoader: suspend () -> SecretSaveTargets,
    private val ioDispatcher: CoroutineDispatcher,
    private val failureText: () -> String,
    private val onSubmissionStarted: (PendingSecretInput) -> Unit = {},
    private val onSubmissionFailed: (PendingSecretInput, Boolean) -> Unit = { _, _ -> },
    private val onSubmissionPersisted: (PendingSecretInput) -> Unit = {},
    private val onSettledForResume: ((sessionId: String, toolCallId: String, outcome: SecretInputOutcome) -> Unit)? = null,
) {
    private val currentSessionId = sessionId

    val pending: StateFlow<PendingSecretInput?> = sessionId
        .flatMapLatest { id -> if (id == null) flowOf(null) else coordinator.observePending(id) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    val outputCards: StateFlow<List<SecretOutputCard>> = sessionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else controller.observeCards(id) }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val allReceipts = MutableStateFlow<List<SecretInputReceipt>>(emptyList())

    private val _settledReceipts = MutableSharedFlow<SecretInputReceipt>(extraBufferCapacity = 8)
    /** 本页本次会话内新落盘（提交、取消或到期）的一次性回执事件，供顶部悬浮胶囊短暂提醒，不随重进会话重复播报。 */
    val settledReceipts: SharedFlow<SecretInputReceipt> = _settledReceipts.asSharedFlow()
    private val notifiedReceiptKeys = LinkedHashSet<Pair<String, String>>()

    private val history: StateFlow<List<SecretInputReceipt>> = sessionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else coordinator.observeHistory(id) }
        .map { records -> records.mapNotNull { it.toReceipt() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        // 监听当前正在展示的待填请求在后台定时到期：仅在同会话内从待填跃迁为已过期且未主动播报过时触发一次提示。
        scope.launch {
            var observedSessionId: String? = null
            var watchedPending: PendingSecretInput? = null
            combine(sessionId, pending, history) { id, currentPending, past ->
                Triple(id, currentPending, past)
            }.collect { (id, currentPending, past) ->
                if (id != observedSessionId) {
                    observedSessionId = id
                    watchedPending = currentPending
                    return@collect
                }
                val previous = watchedPending
                if (currentPending != null) {
                    watchedPending = currentPending
                } else if (previous != null && previous.sessionId == id) {
                    val expired = past.firstOrNull {
                        it.sessionId == previous.sessionId &&
                            it.assistantMessageId == previous.assistantMessageId &&
                            it.toolCallId == previous.toolCallId &&
                            it.status == SecretInputReceipt.Status.EXPIRED
                    }
                    if (expired != null) {
                        watchedPending = null
                        emitSettledNoticeOnce(expired)
                    } else if (past.any { it.toolCallId == previous.toolCallId && it.assistantMessageId == previous.assistantMessageId }) {
                        watchedPending = null
                    }
                }
            }
        }
    }

    private fun emitSettledNoticeOnce(receipt: SecretInputReceipt) {
        val added = synchronized(notifiedReceiptKeys) {
            val key = receipt.assistantMessageId to receipt.toolCallId
            if (!notifiedReceiptKeys.add(key)) {
                false
            } else {
                if (notifiedReceiptKeys.size > 64) {
                    notifiedReceiptKeys.iterator().let { it.next(); it.remove() }
                }
                true
            }
        }
        if (added) {
            _settledReceipts.tryEmit(receipt)
        }
    }

    /**
     * 当前会话的回执：会话记录里已结束的请求按原顺序恢复，重新打开会话或重启应用后仍在；
     * 本页刚提交的回执带有卡片里补填的用户名，同一调用以它为准。
     */
    val receipts: StateFlow<List<SecretInputReceipt>> = combine(sessionId, history, allReceipts) { id, past, all ->
        val live = all.filter { it.sessionId == id }.associateBy { it.toolCallId }
        val pastIds = past.mapTo(HashSet()) { it.toolCallId }
        past.filter { it.sessionId == id }.map { live[it.toolCallId] ?: it } + live.values.filterNot { it.toolCallId in pastIds }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _submission = MutableStateFlow<SecretInputSubmission?>(null)
    val submission: StateFlow<SecretInputSubmission?> = _submission.asStateFlow()
    private val submitted = mutableSetOf<PendingSecretInput>()
    private var submissionOwner: PendingSecretInput? = null
    private var lastSettled: PendingSecretInput? = null

    private fun begin(expected: PendingSecretInput): Boolean {
        if (!scope.isActive || currentSessionId.value != expected.sessionId || pending.value != expected ||
            lastSettled == expected || !submitted.add(expected)) return false
        submissionOwner = expected
        _submission.value = SecretInputSubmission(expected.toolCallId, submitting = true)
        onSubmissionStarted(expected)
        return true
    }

    /**
     * 提交用户输入。请求已不是当前会话的待输入项、或已在提交中时直接清零返回 false。
     * [value] 交给协调器后由其清零；这里在结束时再清一次，防止实现遗漏。
     */
    fun submit(expected: PendingSecretInput, value: CharArray, username: String?): Boolean {
        if (!begin(expected)) {
            value.fill('\u0000')
            return false
        }
        executeSubmission(expected, username, clear = { value.fill('\u0000') }) {
            coordinator.submit(expected, value, username?.trim()?.ifEmpty { null })
        }
        return true
    }

    fun cancel(expected: PendingSecretInput) {
        if (begin(expected)) executeSubmission(expected) { coordinator.cancel(expected) }
    }

    /** 卡片上改用浏览器登录 GitHub 成功后结束当前请求；协调器确认凭据已由登录保存。 */
    fun completeWithGitHubLogin() {
        val expected = pending.value?.takeIf { it.offersGitHubBrowserLogin } ?: return
        if (begin(expected)) executeSubmission(expected) { coordinator.completeWithGitHubLogin(expected) }
    }

    private fun executeSubmission(
        expected: PendingSecretInput,
        username: String? = null,
        clear: () -> Unit = {},
        write: suspend () -> SecretInputOutcome?,
    ) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                val outcome = withContext(NonCancellable) { write() }
                settle(expected, outcome, username)
                if (outcome == null || outcome is SecretInputOutcome.Failed) onSubmissionFailed(expected, outcome == null)
                else {
                    lastSettled = expected
                    onSubmissionPersisted(expected)
                    onSettledForResume?.invoke(expected.sessionId, expected.toolCallId, outcome)
                }
            } catch (cancelled: CancellationException) {
                if (submissionOwner == expected) {
                    submissionOwner = null
                    _submission.value = null
                }
                onSubmissionFailed(expected, false)
                throw cancelled
            } catch (_: Exception) {
                settle(expected, SecretInputOutcome.Failed("SECRET_WRITE_FAILED", failureText()), null)
                onSubmissionFailed(expected, false)
            } finally {
                submitted.remove(expected)
                clear()
            }
        }
    }

    /** 停止本轮时关闭本会话仍在等待的输入请求；请求已不在等待时协调器返回 null。 */
    suspend fun cancelForSession(sessionId: String) {
        val expected = pending.value?.takeIf { it.sessionId == sessionId } ?: return
        val outcome = try {
            coordinator.cancel(expected)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return
        }
        settle(expected, outcome, null)
    }

    private fun settle(expected: PendingSecretInput, outcome: SecretInputOutcome?, username: String?) {
        val status = when (outcome) {
            is SecretInputOutcome.Saved -> SecretInputReceipt.Status.SAVED
            SecretInputOutcome.Cancelled -> SecretInputReceipt.Status.CANCELLED
            SecretInputOutcome.Expired -> SecretInputReceipt.Status.EXPIRED
            is SecretInputOutcome.Failed -> {
                if (submissionOwner == expected)
                    _submission.value = SecretInputSubmission(expected.toolCallId, submitting = false, error = outcome.message)
                return
            }
            null -> null
        }
        if (submissionOwner == expected) {
            submissionOwner = null
            _submission.value = null
        }
        status ?: return
        val receipt = SecretInputReceipt(
            sessionId = expected.sessionId,
            assistantMessageId = expected.assistantMessageId,
            toolCallId = expected.toolCallId,
            status = status,
            destinationLabel = expected.destinationLabel,
            username = username?.trim()?.ifEmpty { null }
                ?: (expected.request.destination as? SecretDestination.GitCredential)?.username,
        )
        allReceipts.value = allReceipts.value.filterNot { it.toolCallId == expected.toolCallId } + receipt
        emitSettledNoticeOnce(receipt)
    }

    /** 设备验证通过后取值；调用方用完立即清零。 */
    fun reveal(card: SecretOutputCard): CharArray? = controller.reveal(card.sessionId, card.slot.name)

    fun saveAs(card: SecretOutputCard, destination: SecretDestination, username: String?, onResult: (SecretInputOutcome) -> Unit) {
        scope.launch {
            val outcome = try {
                withContext(NonCancellable) { controller.saveAs(card.sessionId, card.slot.name, destination, username?.trim()?.ifEmpty { null }) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                SecretInputOutcome.Failed("save_failed", failureText())
            }
            onResult(outcome)
        }
    }

    fun destroy(card: SecretOutputCard) = controller.destroy(card.sessionId, card.slot.name)

    suspend fun saveTargets(): SecretSaveTargets = try {
        withContext(ioDispatcher) { saveTargetsLoader() }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        SecretSaveTargets()
    }

    /**
     * 输入框提醒里“保存到 Git 凭据”：写入设置 › Git 凭据，与设置页保存同一存储。
     * [token] 在这里转成字节并清零；非 ASCII 字符映射为 0，由存储层按无效令牌拒绝。
     */
    fun saveComposerGitToken(host: String, username: String, token: CharArray, onResult: (Boolean) -> Unit) {
        val bytes = ByteArray(token.size) { index -> token[index].code.takeIf { it < 0x80 }?.toByte() ?: 0 }
        token.fill('\u0000')
        scope.launch {
            val saved = try {
                withContext(NonCancellable + ioDispatcher) { gitCredentials().save(host, username, bytes) }
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            } finally {
                bytes.fill(0)
            }
            onResult(saved)
        }
    }
}

private fun SecretInputRecord.toReceipt(): SecretInputReceipt? {
    val status = when (outcome) {
        is SecretInputOutcome.Saved -> SecretInputReceipt.Status.SAVED
        SecretInputOutcome.Cancelled -> SecretInputReceipt.Status.CANCELLED
        SecretInputOutcome.Expired -> SecretInputReceipt.Status.EXPIRED
        is SecretInputOutcome.Failed -> return null
    }
    return SecretInputReceipt(sessionId, assistantMessageId, toolCallId, status, destinationLabel, username)
}

/** 跟在某一组回复之后的保密回执与输出卡。 */
internal data class SecretGroupItems(val receipts: List<SecretInputReceipt>, val cards: List<SecretOutputCard>)

/**
 * 把回执与输出卡严格分到发起调用的回复组：[groupMessageIds] 是当前可见窗口内各组包含的消息 ID。
 * 找不到所属回复（位于未加载的更早历史窗口或原消息已删除）的项不兜底挂到最后一组，避免历史提示被钉在会话底部；
 * 上滑加载更早历史后会自动回到原步骤位置。
 */
internal fun secretItemsByGroup(
    groupMessageIds: List<Set<String>>,
    cards: List<SecretOutputCard>,
    receipts: List<SecretInputReceipt>,
): Map<Int, SecretGroupItems> {
    if (groupMessageIds.isEmpty() || (cards.isEmpty() && receipts.isEmpty())) return emptyMap()
    fun groupOf(messageId: String): Int? = groupMessageIds.indexOfFirst { messageId in it }.takeIf { it >= 0 }
    val receiptGroups = mutableMapOf<Int, MutableList<SecretInputReceipt>>()
    receipts.forEach { receipt ->
        val groupIndex = groupOf(receipt.assistantMessageId) ?: return@forEach
        receiptGroups.getOrPut(groupIndex, ::mutableListOf) += receipt
    }
    val cardGroups = mutableMapOf<Int, MutableList<SecretOutputCard>>()
    cards.forEach { card ->
        val groupIndex = groupOf(card.assistantMessageId) ?: return@forEach
        cardGroups.getOrPut(groupIndex, ::mutableListOf) += card
    }
    return (receiptGroups.keys + cardGroups.keys).associateWith {
        SecretGroupItems(receiptGroups[it].orEmpty(), cardGroups[it].orEmpty())
    }
}

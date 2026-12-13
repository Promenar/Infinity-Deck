package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import kotlinx.serialization.json.JsonObject

@Suppress("FunctionName")
internal fun RichSessionTrace(db: InfinityDatabase, policy: AdbTracePolicy): RichSessionTrace =
    RichSessionTrace(db, policy) { deadline, theaterSessionId, allowText ->
        AndroidRichTraceRecords(RichTraceStore(db, deadline, theaterSessionId, allowText))
    }

private class AndroidRichTraceRecords(private val store: RichTraceStore) : RichTraceRecords {
    override fun messageIds(session: String): List<String> =
        store.messageIds(session)

    override fun upperBound(session: String): Pair<String, Long>? =
        store.upperBound(session)

    override fun page(session: String, before: String?, limit: Int): List<MessageEntity> =
        store.page(session, before, limit)

    override fun message(session: String, id: String): MessageEntity? =
        store.message(session, id)

    override fun assistantBatch(session: String, after: String?, limit: Int): List<MessageEntity> =
        store.assistantBatch(session, after, limit)

    override fun ledger(session: String, assistant: String): List<ToolExecutionLedgerEntity> =
        store.ledger(session, assistant)

    override fun storyRoomLock(session: String): Boolean? =
        store.storyRoomLock(session)

    override fun storySnapshotRecords(session: String): List<JsonObject> =
        store.storySnapshotRecords(session)

    override fun explicitReceipt(session: String, owner: String, call: String, id: String): MessageEntity? =
        store.explicitReceipt(session, owner, call, id)

    override fun hasOtherPossibleOwner(session: String, receipt: String, owner: String, call: String): Boolean =
        store.hasOtherPossibleOwner(session, receipt, owner, call)

    override fun receiptOwners(session: String, receipt: MessageEntity): List<String> =
        store.receiptOwners(session, receipt)

    override fun precedingAssistant(session: String, receipt: String): String? =
        store.precedingAssistant(session, receipt)

    override fun receipts(session: String, owner: String, call: String, parentLinked: Boolean): List<MessageEntity> =
        store.receipts(session, owner, call, parentLinked)
}

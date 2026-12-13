package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.catalog.isManualStateAnchor

internal class StoryBranchHeadResolver(
    private val scope: StoryScope,
    private val groups: StorySyncGroups,
    messagesInInsertionOrder: List<MessageEntity>,
    private val committedHostAnchors: Set<String>,
) {
    private val children = messagesInInsertionOrder.groupBy { it.parentMessageId }
    private val insertionOrder = messagesInInsertionOrder.mapIndexed { index, row -> row.id to index }.toMap()
    private val readableGroups = mutableMapOf<String, Boolean>()

    fun resolve(entry: MessageEntity, preferRecentConversation: Boolean): MessageEntity {
        val currentId = scope.activeHeadMessageId
        if (!preferRecentConversation && currentId == entry.id) return entry
        val progressOrder = if (preferRecentConversation) {
            compareBy<Progress>({ it.message?.createdAt }, { it.conversationDepth }, { it.message?.id })
        } else {
            // 精确回退入口仍按原有同步组深度优先规则选择续线。
            compareBy<Progress>({ it.pathDepth }, { it.message?.createdAt }, { insertionOrder[it.message?.id] })
        }
        val pathOrder = compareBy(progressOrder) { path: Path -> path.progress }
            .thenBy { insertionOrder.getValue(it.head.id) }
        val start = Path(entry, entry, Progress(progressMessage(entry, preferRecentConversation), 0, 0), 0)
        val pending = ArrayDeque(listOf(start))
        val visited = hashSetOf(entry.id)
        var best: Path? = null
        while (pending.isNotEmpty()) {
            val path = pending.removeLast()
            if (path.row.id == currentId && path.row.id != entry.id && path.row.id == path.head.id) {
                return path.head
            }
            val next = children[path.row.id].orEmpty().mapNotNull { child ->
                readableStep(child)?.takeIf { visited.add(it.id) }
            }
            if (next.isEmpty() && (best == null || pathOrder.compare(path, best) > 0)) best = path
            for (row in next) {
                val stateAnchor = groups[row] == null && (row.isManualStateAnchor() || row.id in committedHostAnchors)
                pending.addLast(path.extend(row, progressMessage(row, preferRecentConversation), stateAnchor))
            }
        }
        return best?.head ?: entry
    }

    private fun progressMessage(row: MessageEntity, preferRecentConversation: Boolean): MessageEntity? {
        val group = groups[row]
        return when {
            group == null -> row.takeIf { it.content.isNotBlank() }
            preferRecentConversation -> group.messages.lastOrNull { it.content.isNotBlank() }
            else -> row
        }
    }

    private fun readableStep(child: MessageEntity): MessageEntity? {
        if (!canRead(child)) return null
        val group = groups[child]
        if (group != null) return group.tail.takeIf { child.id == group.root.id && canRead(group) }
        if (StorySyncTurnCodec.isTagged(child.turnContext)) return null
        if (StorySyncTurnCodec.isReply(child.turnContext)) {
            val source = groups.replyGroup(child) ?: return null
            if (!canRead(source)) return null
        }
        return child
    }

    private fun canRead(row: MessageEntity): Boolean =
        scope.access.isVisibleToReader(row.visibleToJson, scope.viewer) && scope.knows(row, scope.viewer)

    private fun canRead(group: StorySyncGroup): Boolean = readableGroups.getOrPut(group.id) {
        group.messages.all(::canRead)
    }

    private data class Progress(val message: MessageEntity?, val conversationDepth: Int, val pathDepth: Int)

    private data class Path(
        val row: MessageEntity,
        val head: MessageEntity,
        val progress: Progress,
        val depth: Int,
    ) {
        fun extend(next: MessageEntity, conversation: MessageEntity?, stateAnchor: Boolean): Path {
            val nextDepth = depth + 1
            val nextProgress = if (conversation != null) Progress(conversation, progress.conversationDepth + 1, nextDepth) else progress
            // 状态只能连续附在同一条会话末梢上，不能跨越空白私聊或其它空节点。
            val nextHead = if (conversation != null || (head.id == row.id && stateAnchor)) next else head
            return Path(next, nextHead, nextProgress, nextDepth)
        }
    }
}

internal fun MessageEntity.isPublicSilentHostAnchor(): Boolean =
    storyAuthorKind == "GM" && visibleToJson == null && content.isBlank()

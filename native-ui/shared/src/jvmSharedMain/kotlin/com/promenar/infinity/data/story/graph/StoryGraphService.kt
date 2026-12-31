package com.promenar.infinity.data.story.graph

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.rag.ExtractionResult
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.access.authorDisplayName
import com.promenar.infinity.data.story.access.key
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.retrieval.StoryArtifactStore
import com.promenar.infinity.data.story.retrieval.storyFingerprint
import java.text.Normalizer
import java.util.Collections
import java.util.Locale
import java.util.WeakHashMap
import java.lang.ref.WeakReference
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class StoryGraphFact(
    val source: String,
    val relation: String,
    val target: String,
    val confidence: Double = 1.0,
)

@Serializable
data class StoryGraphNode(val name: String, val aliases: List<String> = emptyList(), val type: String = "concept")

data class StoryGraphProjection(
    val nodes: List<StoryGraphNode>,
    val edges: List<StoryGraphFact>,
    val paths: List<List<StoryGraphFact>>,
)

class StoryGraphService(private val db: InfinityDatabase, clock: () -> Long = System::currentTimeMillis) {
    private val artifacts = StoryArtifactStore(db, clock)
    private val access = StoryAccessPolicy(db)
    private val cache = LinkedHashMap<CacheKey, CachedProjection>(32, 0.75f, true)

    init {
        synchronized(instanceCaches) {
            instanceCaches.getOrPut(db) { mutableListOf() }.apply {
                removeAll { it.get() == null }
                add(WeakReference(cache))
            }
        }
    }

    suspend fun extractionInput(scope: StoryScope, sourceIds: List<String>): String = db.runInDatabaseTransaction {
        access.requireCurrent(scope, verifyHistory = true)
        val sources = sourceIds.map { id ->
            requireNotNull(scope.messagesById[id]) { "图谱来源须位于活跃消息链" }
        }
        require(sources.isNotEmpty() && sourceIds.distinct().size == sourceIds.size)
        require(sourceIds.zipWithNext().all { (a, b) -> scope.chainOrder.getValue(a) < scope.chainOrder.getValue(b) })
        sources.joinToString("\n") { message ->
            require(scope.allows(message.visibleToJson)) { "图谱抽取输入含有越权来源" }
            buildJsonObject {
                put("speaker", scope.authorDisplayName(message))
                put("seatId", message.storyParticipantId)
                put("authorKind", message.storyAuthorKind)
                put("content", message.content)
            }.toString()
        }
    }

    /** 回调可直接适配既有 GraphExtractor.extractCandidate，不调用任何既有图谱表。 */
    suspend fun extractAndRecord(
        scope: StoryScope, sourceIds: List<String>, extract: suspend (String) -> ExtractionResult,
    ): Boolean {
        val input = extractionInput(scope, sourceIds)
        access.requireCurrent(scope)
        val result = extract(input)
        if (!result.isSuccess) return false
        val nodes = result.nodes.map { node ->
            val metadata = node.metadata?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
            val aliases = (metadata?.get("aliases") as? JsonArray).orEmpty().mapNotNull {
                (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content
            }
            StoryGraphNode(node.name, aliases, node.type)
        }
        record(scope, sourceIds, result.edges.map { StoryGraphFact(it.source, it.relation, it.target, it.weight) }, nodes)
        return true
    }

    suspend fun record(
        scope: StoryScope, sourceIds: List<String>, facts: List<StoryGraphFact>, nodes: List<StoryGraphNode> = emptyList(),
    ) {
        val clean = facts.mapNotNull { fact ->
            val source = fact.source.trim()
            val target = fact.target.trim()
            val relation = fact.relation.trim()
            if (source.isEmpty() || target.isEmpty() || relation.isEmpty() || !fact.confidence.isFinite()) null
            else StoryGraphFact(source, relation, target, fact.confidence.coerceIn(0.0, 1.0))
        }
        val named = nodes.filter { it.name.isNotBlank() }.map { it.copy(name = it.name.trim()) }
        artifacts.save(
            scope, StoryArtifactKind.GRAPH, "conversation", storyFingerprint(*sourceIds.toTypedArray()),
            sourceIds, Evidence(clean, named),
        )
    }

    suspend fun query(scope: StoryScope, query: String, maxHops: Int = 2, maxPaths: Int = 24): StoryGraphProjection = db.runInDatabaseTransaction {
        require(maxHops in 1..4 && maxPaths in 1..100)
        // 先取得实际来源和产物版本。不能仅依赖最大时间戳：同毫秒覆盖、原地编辑及同步写入均可能保留时间戳。
        val inputs = artifacts.readInputs(scope, StoryArtifactKind.GRAPH)
        val key = CacheKey(
            scope.sessionId, scope.activeHeadMessageId, scope.headRevision, scope.policyRevision, scope.viewer.key,
            scope.speaker.key, scope.audienceKey, inputs.rows.size, inputs.rows.maxOfOrNull { it.createdAt },
            storyFingerprint(query), maxHops, maxPaths,
        )
        val sourcePermissions = inputs.links.values.flatten().map { it.messageId }.distinct().associateWith { id ->
            val message = scope.messagesById[id]
            if (message == null) null else SourcePermission(
                with(artifacts) { message.sourceFields() }, scope.chainOrder.getValue(id),
                scope.allows(message.visibleToJson) && scope.knows(message),
            )
        }
        val artifactPermissions = inputs.rows.map { row ->
            row.anchorMessageId in scope.activeAncestorIds && scope.allows(row.visibleToJson)
        }
        val version = GraphVersion(scope.room, inputs, sourcePermissions, artifactPermissions)
        synchronized(cache) { cache[key] }?.takeIf { it.version == version }?.let {
            return@runInDatabaseTransaction it.projection
        }
        val evidence = artifacts.read<Evidence>(scope, StoryArtifactKind.GRAPH, inputs = inputs)
        val projection = project(evidence.map { it.payload }, normalized(query), maxHops, maxPaths)
        synchronized(cache) {
            cache[key] = CachedProjection(version, projection)
            if (cache.size > 32) cache.remove(cache.keys.first())
        }
        projection
    }

    fun evictSession(sessionId: String) {
        // 同一数据库可能由编排器、快照和管理器各持有一个服务实例。
        val caches = synchronized(instanceCaches) {
            instanceCaches[db]?.mapNotNull { it.get() }.orEmpty()
        }
        caches.forEach { rows -> synchronized(rows) { rows.keys.removeAll { it.sessionId == sessionId } } }
    }

    internal fun cachedSessions(): Set<String> = synchronized(cache) { cache.keys.mapTo(hashSetOf()) { it.sessionId } }

    private fun project(evidence: List<Evidence>, query: String, maxHops: Int, maxPaths: Int): StoryGraphProjection {
        if (query.isBlank()) return StoryGraphProjection(emptyList(), emptyList(), emptyList())
        val facts = evidence.flatMap { it.facts }.sortedWith(factOrder).distinctBy {
            Triple(normalized(it.source), normalized(it.relation), normalized(it.target))
        }
        val names = evidence.flatMap { it.nodes } + facts.flatMap { listOf(StoryGraphNode(it.source), StoryGraphNode(it.target)) }
        val nodes = names.groupBy { normalized(it.name) }.mapValues { (_, group) ->
            val name = group.map { it.name }.min()
            val aliases = (group.map { it.name } + group.flatMap { it.aliases })
                .filter { it.isNotBlank() && it != name }.distinct().sorted()
            StoryGraphNode(name, immutable(aliases), group.map { it.type }.filter { it != "concept" }.minOrNull() ?: "concept")
        }
        val starts = nodes.keys.filter { id ->
            val spellings = listOf(id) + nodes.getValue(id).aliases.map(::normalized).filter(String::isNotBlank)
            spellings.any { it in query || query in it }
        }.sorted()
        val paths = mutableListOf<List<StoryGraphFact>>()
        val collected = linkedSetOf<StoryGraphFact>()
        val visitedNodes = starts.toMutableSet()
        val neighbors = facts.flatMap { edge ->
            val from = normalized(edge.source)
            val to = normalized(edge.target)
            if (from == to) listOf(from to edge) else listOf(from to edge, to to edge)
        }.groupBy({ it.first }, { it.second })
        val queue = ArrayDeque(starts.map { Walk(it, setOf(it), emptyList()) })
        while (queue.isNotEmpty() && paths.size < maxPaths) {
            val walk = queue.removeFirst()
            for (edge in neighbors[walk.node].orEmpty()) {
                val from = normalized(edge.source)
                val to = normalized(edge.target)
                val next = if (from == walk.node) to else from
                if (next in walk.seen && (from != to || walk.edges.isNotEmpty())) continue
                val path = walk.edges + edge
                if (paths.none { it == path || it == path.asReversed() }) {
                    paths += immutable(path)
                    collected += edge
                    visitedNodes += next
                }
                if (path.size < maxHops && next !in walk.seen) queue.addLast(Walk(next, walk.seen + next, path))
                if (paths.size == maxPaths) break
            }
        }
        return StoryGraphProjection(
            immutable(visitedNodes.sorted().map(nodes::getValue)), immutable(collected.sortedWith(factOrder)), immutable(paths),
        )
    }

    private fun normalized(value: String) = Normalizer.normalize(value.trim(), Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    private fun <T> immutable(items: List<T>): List<T> = Collections.unmodifiableList(items)

    @Serializable
    private data class Evidence(val facts: List<StoryGraphFact>, val nodes: List<StoryGraphNode>)
    private data class Walk(val node: String, val seen: Set<String>, val edges: List<StoryGraphFact>)
    private data class CacheKey(
        val sessionId: String, val activeHeadMessageId: String?, val headRevision: Long, val policyRevision: Long,
        val viewerKey: String, val speakerKey: String, val outputAudienceKey: String,
        val artifactCount: Int, val latestArtifactAt: Long?,
        val queryHash: String, val maxHops: Int, val maxPaths: Int,
    )

    private data class SourcePermission(val fields: StoryArtifactStore.SourceFields, val position: Int, val allowed: Boolean)
    private data class GraphVersion(
        val room: com.promenar.infinity.data.story.storage.StoryRoomEntity,
        val inputs: StoryArtifactStore.ReadInputs,
        val sourcePermissions: Map<String, SourcePermission?>,
        val artifactPermissions: List<Boolean>,
    )
    private data class CachedProjection(val version: GraphVersion, val projection: StoryGraphProjection)

    private companion object {
        val instanceCaches = WeakHashMap<InfinityDatabase, MutableList<WeakReference<LinkedHashMap<CacheKey, CachedProjection>>>>()
        val factOrder = compareByDescending<StoryGraphFact> { it.confidence }
            .thenBy { it.source }.thenBy { it.relation }.thenBy { it.target }
    }
}

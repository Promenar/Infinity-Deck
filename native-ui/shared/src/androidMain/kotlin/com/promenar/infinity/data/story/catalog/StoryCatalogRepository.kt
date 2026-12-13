package com.promenar.infinity.data.story.catalog

import androidx.room.useWriterConnection
import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.story.interop.*
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.storage.*
import com.promenar.infinity.utils.InfinityLogger
import java.io.File
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.serialization.json.*

class StoryCatalogRepository(
    private val db: InfinityDatabase,
    avatarDirectory: File,
    private val portraits: StoryPortraitStore,
    private val clock: () -> Long = System::currentTimeMillis,
    internal val loreIndex: StoryLoreEmbeddingService? = null,
) {
    constructor(db: InfinityDatabase, avatarDirectory: File, clock: () -> Long = System::currentTimeMillis) : this(
        db, avatarDirectory,
        StoryPortraitStore(StoryPortraitStore.directoryIn(requireNotNull(avatarDirectory.absoluteFile.parentFile))),
        clock,
    )

    constructor(db: InfinityDatabase, avatarDirectory: File, loreIndex: StoryLoreEmbeddingService) : this(
        db, avatarDirectory,
        StoryPortraitStore(StoryPortraitStore.directoryIn(requireNotNull(avatarDirectory.absoluteFile.parentFile))),
        loreIndex = loreIndex,
    )

    private val cards = db.characterCardDao()
    private val personas = db.playerPersonaDao()
    private val books = db.lorebookDao()
    private val rooms = db.storyRoomDao()
    private val avatars = StoryAvatarStore(avatarDirectory)
    private val roomPortraitBackfillMutex = Mutex()
    @Volatile private var roomPortraitsBackfilled = false

    internal suspend fun validateAvatarPath(path: String?) {
        path?.let { avatars.requireFile(it) }
    }

    suspend fun getCharacter(id: String): CharacterCardEntity? = cards.getById(id)

    suspend fun saveCharacter(card: CharacterCardEntity): CharacterCardEntity = changePortraitReferences { removed ->
        val previous = cards.getById(card.id)
        val previousManifest = previous?.portraitManifest() ?: StoryPortraitManifest()
        val nextManifest = card.readPortraitManifest()
        validatePortraitChange(previousManifest, nextManifest, removed)
        saveCharacterWithAvatar(card, previous?.avatarPath).also { saved ->
            syncChangedRoomPortraits(saved, previousManifest, nextManifest, removed)
        }
    }

    internal suspend fun saveCharacterWithAvatar(
        card: CharacterCardEntity, previousPath: String?, excludeParticipantId: String? = null,
    ): CharacterCardEntity {
        val changed = previousPath != card.avatarPath
        if (changed) validateAvatarPath(card.avatarPath)
        val saved = saveCharacterRow(card)
        if (changed) {
            releaseAvatar(previousPath)
            rooms.syncCharacterAvatar(card.id, previousPath, saved.avatarPath, saved.updatedAt, excludeParticipantId)
        }
        return saved
    }

    internal suspend fun saveCharacterRow(card: CharacterCardEntity): CharacterCardEntity {
        require(card.name.isNotBlank())
        requireNotNull(StoryJson.decode(card.tagsJson).storyStrings())
        requireNotNull(StoryJson.decode(card.alternateGreetingsJson).storyStrings())
        return card.copy(updatedAt = clock()).also { cards.save(it) }
    }

    suspend fun copyCharacter(id: String, name: String? = null): CharacterCardEntity = db.withTransaction {
        val original = requireNotNull(cards.getById(id))
        saveCharacterRow(original.copy(id = storyId(), name = name ?: original.name, createdAt = clock()))
    }

    suspend fun deleteCharacter(id: String): Int = changePortraitReferences { removed ->
        val card = cards.getById(id)
        removed += card?.portraitManifest()?.allPaths().orEmpty()
        releaseAvatar(card?.avatarPath)
        cards.delete(id)
    }

    suspend fun deleteCharacterCard(cardId: String): Int = deleteCharacter(cardId)

    // 引用事务提交或回滚后再回收。第二个事务中的检查与文件删除共用写锁。
    internal suspend fun <T> changePortraitReferences(block: suspend (MutableSet<String>) -> T): T {
        val parent = coroutineContext[PortraitChanges]
        if (parent?.owner === this) return db.withTransaction { block(parent.removed) }
        requireIndependentMediaTransaction()
        val changes = PortraitChanges(this)
        return try {
            withContext(changes) { db.withTransaction { block(changes.removed) } }
        } finally {
            try {
                collectUnusedPortraits(changes.removed)
            } finally {
                try {
                    collectUnusedAvatars(changes.avatars)
                } catch (_: Exception) {
                    InfinityLogger.log("剧场头像回收失败")
                }
            }
        }
    }

    private suspend fun requireIndependentMediaTransaction() {
        // 检查继承的 Room 连接，兼容外层事务切换过协程调度器的情况。
        check(!db.inTransaction() && db.useWriterConnection { !it.inTransaction() }) {
            "剧场媒体变更须通过资料库开启外层事务"
        }
    }

    private class PortraitChanges(val owner: StoryCatalogRepository) : AbstractCoroutineContextElement(Key) {
        val removed = linkedSetOf<String>()
        val avatars = linkedSetOf<String>()
        companion object Key : CoroutineContext.Key<PortraitChanges>
    }

    internal suspend fun releaseAvatar(path: String?) {
        if (path != null) checkNotNull(coroutineContext[PortraitChanges]).avatars += path
    }

    suspend fun discardUnreferencedAvatar(path: String?) {
        collectUnusedAvatars(setOfNotNull(path?.takeIf(String::isNotBlank)))
    }

    suspend fun collectUnusedAvatars(candidates: Set<String>) {
        if (candidates.isEmpty()) return
        val parent = coroutineContext[PortraitChanges]
        if (parent?.owner === this) {
            parent.avatars += candidates
            return
        }
        withContext(NonCancellable) {
            requireIndependentMediaTransaction()
            db.withTransaction {
                val retained = db.characterCardDao().getAll().mapNotNull { it.avatarPath } +
                    db.playerPersonaDao().getAll().mapNotNull { it.avatarPath } +
                    db.agentDao().getAll().mapNotNull { it.avatarPath } +
                    rooms.getParticipantAvatarPaths() + rooms.getPlayerAvatarPaths()
                val unreferenced = candidates - retained.toSet()
                if (unreferenced.isEmpty()) return@withTransaction
                val identities = retained.mapNotNull { avatars.managedIdentity(it) }.toSet()
                for (candidate in unreferenced) {
                    val identity = avatars.managedIdentity(candidate) ?: continue
                    if (identity !in identities) runCatching { avatars.discard(candidate) }
                }
            }
        }
    }

    suspend fun sweepOrphanStoryMedia() {
        collectUnusedPortraits(portraits.managedFiles())
    }

    internal suspend fun collectUnusedPortraits(candidates: Set<String>) {
        if (candidates.isEmpty()) return
        withContext(NonCancellable) {
            db.withTransaction {
                val retained = hashSetOf<String>()
                cards.getAll().forEach {
                    val manifest = runCatching { it.readPortraitManifest() }.getOrNull() ?: return@withTransaction
                    retained += manifest.allPaths()
                }
                rooms.getAllParticipantSnapshots().forEach {
                    val seat = runCatching { storySnapshotJson.decodeFromString<StoryActorSnapshot>(it) }.getOrNull()
                        ?: return@withTransaction
                    retained += seat.portraitManifest?.allPaths().orEmpty()
                    retained += seat.roomPortraitOverride?.paths().orEmpty()
                    retained += seat.roomPortraitOverrideManifest?.allPaths().orEmpty()
                }
                val managedRetained = retained.mapNotNullTo(hashSetOf(), portraits::managedIdentity)
                (candidates - retained).forEach { path ->
                    if (portraits.managedIdentity(path) !in managedRetained) {
                        // 磁盘清理失败时数据库已提交，保留文件供后续重试。
                        runCatching { portraits.discard(path) }
                    }
                }
            }
        }
    }

    internal suspend fun availablePortraits(manifest: StoryPortraitManifest): StoryPortraitManifest =
        portraits.availableManifest(manifest)

    internal suspend fun validatePortraitPaths(paths: Collection<String>) = portraits.validatePaths(paths)

    @Suppress("UNUSED_PARAMETER")
    suspend fun importPortraitAsset(
        bytes: ByteArray, fileNameHint: String? = null, mimeType: String? = null,
    ): StoryPortraitAsset = portraits.importAsset(bytes)

    @Suppress("UNUSED_PARAMETER")
    suspend fun importPortraitAssetFromFile(file: File, mimeType: String? = null): StoryPortraitAsset =
        portraits.importAssetFromFile(file)

    internal suspend fun importPortraitAssetWithCover(bytes: ByteArray, coverBytes: ByteArray?): StoryPortraitAsset =
        portraits.importAsset(bytes, coverBytes)

    internal suspend fun importAnimatedPortraitWithCover(
        source: File,
        crop: com.promenar.infinity.ui.avatar.NormalizedCropRect,
    ): StoryPortraitAsset = StoryAnimatedMediaHelper(portraits).importWithCover(source, crop)

    internal suspend fun exportAnimatedPortraitAsMp4(
        context: android.content.Context,
        source: File,
        crop: com.promenar.infinity.ui.avatar.NormalizedCropRect,
        startMs: Long,
        endMs: Long?,
        destination: File,
    ): File = StoryAnimatedMediaHelper(portraits).exportLoopMp4(
        context = context,
        source = source,
        crop = crop,
        startMs = startMs,
        endMs = endMs,
        destination = destination,
    )

    suspend fun discardUnreferencedPortrait(asset: StoryPortraitAsset?) =
        collectUnusedPortraits(asset?.paths().orEmpty().toSet())

    suspend fun renderFaceFirstAvatarPng(
        sourcePath: String, centerXFraction: Float = 0.5f, centerYFraction: Float = 0.25f, cropScale: Float = 1f,
    ): ByteArray = portraits.renderFaceFirstAvatarPng(sourcePath, centerXFraction, centerYFraction, cropScale)

    suspend fun updateRoomPortraitMode(sessionId: String, mode: StoryPortraitDisplayMode?): StoryRoomEntity =
        db.withTransaction {
            val room = requireNotNull(rooms.getRoom(sessionId)) { "剧场房间不存在" }
            val snapshot = room.playerSnapshot()
            if (snapshot.portraitDisplayMode == mode?.key) return@withTransaction room
            room.copy(playerSnapshotJson = storySnapshotJson.encodeToString(snapshot.copy(portraitDisplayMode = mode?.key)),
                updatedAt = clock()).also { check(rooms.updateRoom(it) == 1) }
        }

    suspend fun updateCharacterPortraitManifest(cardId: String, manifest: StoryPortraitManifest): CharacterCardEntity =
        editPortraitManifest(cardId) { manifest }

    suspend fun setCharacterDefaultPortrait(cardId: String, asset: StoryPortraitAsset?): CharacterCardEntity =
        editPortraitManifest(cardId) { it.copy(default = asset) }

    suspend fun setCharacterExpressionPortrait(cardId: String, mood: StoryMood, asset: StoryPortraitAsset?): CharacterCardEntity =
        editPortraitManifest(cardId) { manifest ->
            manifest.copy(expressions = if (asset == null) manifest.expressions - mood.key
            else manifest.expressions + (mood.key to asset))
        }

    private suspend fun editPortraitManifest(
        cardId: String, transform: (StoryPortraitManifest) -> StoryPortraitManifest,
    ): CharacterCardEntity = changePortraitReferences { removed ->
        val card = requireNotNull(cards.getById(cardId))
        val previous = card.readPortraitManifest()
        val next = transform(previous)
        validatePortraitChange(previous, next, removed)
        saveCharacterRow(card.withPortraitManifest(next)).also { saved ->
            syncChangedRoomPortraits(saved, previous, next, removed)
        }
    }

    private suspend fun validatePortraitChange(
        previous: StoryPortraitManifest, next: StoryPortraitManifest, removed: MutableSet<String>,
    ) {
        val previousPaths = previous.allPaths()
        val nextPaths = next.allPaths()
        portraits.validatePaths(nextPaths - previousPaths)
        removed += previousPaths - nextPaths
    }

    private suspend fun syncChangedRoomPortraits(
        card: CharacterCardEntity, previous: StoryPortraitManifest, next: StoryPortraitManifest, removed: MutableSet<String>,
    ) {
        if (previous == next) return
        val changedAssets = StoryPortraitManifest(
            default = next.default.takeUnless { it == previous.default },
            expressions = next.expressions.filter { (key, asset) ->
                StoryMood.fromKey(key) != null && asset != previous.expressions[key]
            },
        )
        val changes = portraitSlotChanges(previous, next, portraits.availableManifest(changedAssets))
        if (changes.isEmpty()) return
        for (seat in rooms.getCharacterPortraitParticipants(card.id)) {
            updateRoomPortraitSlots(seat, changes, card.updatedAt, removed)
        }
    }

    suspend fun syncMissingRoomPortraitsFromLibrary(): Int {
        requireIndependentMediaTransaction()
        return db.withTransaction {
            val empty = StoryPortraitManifest()
            val changesByCard = mutableMapOf<String, List<PortraitSlotChange>>()
            val updatedAt = clock()
            rooms.getLinkedPortraitParticipants().count { seat ->
                val cardId = seat.characterCardId ?: return@count false
                val changes = changesByCard.getOrPut(cardId) {
                    val available = portraits.availableManifest(cards.getById(cardId)?.portraitManifest() ?: empty)
                    portraitSlotChanges(empty, available, available)
                }
                updateRoomPortraitSlots(seat, changes, updatedAt)
            }
        }
    }

    suspend fun ensureRoomPortraitsBackfilled() {
        if (roomPortraitsBackfilled) return
        roomPortraitBackfillMutex.withLock {
            if (roomPortraitsBackfilled) return
            syncMissingRoomPortraitsFromLibrary()
            currentCoroutineContext().ensureActive()
            roomPortraitsBackfilled = true
        }
    }

    private data class PortraitSlotChange(
        val mood: StoryMood?, val previous: StoryPortraitAsset?, val next: StoryPortraitAsset?,
    )

    private fun portraitSlotChanges(
        previous: StoryPortraitManifest, next: StoryPortraitManifest, available: StoryPortraitManifest,
    ): List<PortraitSlotChange> = buildList {
        fun record(
            mood: StoryMood?, old: StoryPortraitAsset?, requested: StoryPortraitAsset?, safe: StoryPortraitAsset?,
        ) {
            // 历史路径无法安全复制时跳过该槽。只有显式清除才移除旧值。
            if (old != requested && (requested == null || safe != null) && old != safe) {
                add(PortraitSlotChange(mood, old, safe))
            }
        }
        record(null, previous.default, next.default, available.default)
        for (mood in StoryMood.entries) {
            record(mood, previous.expressions[mood.key], next.expressions[mood.key], available.expressions[mood.key])
        }
    }

    private suspend fun updateRoomPortraitSlots(
        seat: SessionParticipantEntity, changes: List<PortraitSlotChange>, updatedAt: Long,
        removed: MutableSet<String>? = null,
    ): Boolean {
        if (changes.isEmpty()) return false
        // 严格校验快照，再在原 JSON 上逐槽修改，保留未识别的字段及损坏快照原文。
        val (json, stored) = runCatching {
            val original = StoryJson.decode(seat.characterSnapshotJson).jsonObject
            original to storySnapshotJson.decodeFromJsonElement<StoryActorSnapshot>(original).portraitManifest
        }.getOrNull() ?: return false
        val manifest = (json["portraitManifest"] as? JsonObject).orEmpty().toMutableMap()
        val expressions = (manifest["expressions"] as? JsonObject).orEmpty().toMutableMap()
        var updated = false
        for ((mood, previous, next) in changes) {
            val current = if (mood == null) stored?.default else stored?.expressions?.get(mood.key)
            if (current != previous) continue
            val slots = if (mood == null) manifest else expressions
            val key = mood?.key ?: "default"
            if (next == null) slots.remove(key) else slots[key] = storySnapshotJson.encodeToJsonElement(next)
            if (mood != null) manifest["expressions"] = JsonObject(expressions)
            removed?.addAll(previous?.paths().orEmpty())
            updated = true
        }
        if (!updated) return false
        val snapshot = JsonObject(json + ("portraitManifest" to JsonObject(manifest)))
        check(rooms.updateParticipantPortraitSnapshot(seat.id, snapshot.toString(), updatedAt) == 1)
        return true
    }

    suspend fun updateCharacterAvatar(cardId: String, imageBytes: ByteArray?): CharacterCardEntity =
        changePortraitReferences {
            val card = requireNotNull(cards.getById(cardId)) { "剧场角色不存在" }
            saveCharacterWithAvatar(card.copy(avatarPath = stageAvatar(imageBytes)), card.avatarPath)
        }

    private suspend fun stageAvatar(imageBytes: ByteArray?): String? {
        if (imageBytes == null) return null
        // 写入和登记不可被取消隔开，回滚后也会检查新文件是否仍有引用。
        return withContext(NonCancellable) { avatars.saveImage(imageBytes).also { releaseAvatar(it) } }
    }

    suspend fun searchCharacters(keyword: String = "", tags: Set<String> = emptySet()): List<CharacterCardEntity> =
        filterCharacters(cards.getAll(), keyword, tags)

    fun observeCharacters(keyword: String = "", tags: Set<String> = emptySet()): Flow<List<CharacterCardEntity>> =
        cards.observeAll().map { filterCharacters(it, keyword, tags) }

    private fun filterCharacters(rows: List<CharacterCardEntity>, keyword: String, tags: Set<String>) = rows.filter { row ->
        val cardTags = Json.parseToJsonElement(row.tagsJson).storyStrings().orEmpty()
        tags.all { tag -> cardTags.any { it.equals(tag, ignoreCase = true) } } &&
            (listOf(row.name, row.description, row.descriptionShort, row.personality) + cardTags).any {
                it.contains(keyword.trim(), ignoreCase = true)
            }
    }

    suspend fun importCharacterJson(json: String, importEmbeddedLorebook: Boolean = false): StoryCharacterImport =
        importCard(SillyTavernCardCodec.decode(json), importEmbeddedLorebook, null)

    suspend fun importCharacterCard(png: ByteArray): StoryCharacterImport = importCharacterPng(png)

    suspend fun importCharacterPng(png: ByteArray, importEmbeddedLorebook: Boolean = false): StoryCharacterImport {
        require(png.size <= 32 * 1024 * 1024) { "PNG 大小超出剧场头像限制" }
        val source = png.copyOf()
        val imported = withContext(Dispatchers.IO) { SillyTavernPngCodec.readCardFromPng(source) }
        return withContext(NonCancellable) {
            val avatar = avatars.saveImported(source)
            var portrait: StoryPortraitAsset? = null
            try {
                val asset = portraits.importAsset(avatars.sanitizePng(source))
                portrait = asset
                importCard(imported, importEmbeddedLorebook, avatar, asset)
            } catch (error: Exception) {
                runCatching { avatars.discard(avatar) }
                portrait?.paths()?.forEach { runCatching { portraits.discard(it) } }
                throw error
            }
        }
    }

    private suspend fun importCard(
        imported: ImportedCharacterCard, embed: Boolean, avatar: String?, portrait: StoryPortraitAsset? = null,
    ): StoryCharacterImport =
        db.withTransaction {
            val card = imported.card.copy(rawExtensionsJson = JsonObject(imported.card.rawExtensionsJson - STORY_PORTRAIT_EXTENSION))
            val overrides = card.modelOverride.storyObject()
            val tts = card.ttsOverride.storyObject()
            val row = CharacterCardEntity(
                id = storyId(), name = card.name, descriptionShort = card.introduction.orEmpty(), avatarPath = avatar,
                description = card.description, personality = card.personality, scenario = card.scenario,
                firstMessage = card.firstMessage, alternateGreetingsJson = card.alternateGreetings.storyJsonArray().toString(),
                messageExamples = card.messageExample, systemPrompt = card.systemPrompt,
                postHistoryInstructions = card.postHistoryInstructions, secretNotes = card.secretNotes.orEmpty(),
                tagsJson = card.tags.storyJsonArray().toString(), modelId = overrides?.get("modelId").storyString(),
                samplingJson = overrides?.get("sampling")?.toString(), speechModelId = tts?.get("speechModelId").storyString(),
                voiceId = tts?.get("voiceId").storyString(), rawExtensionsJson = card.rawExtensionsJson.toString(),
                rawSpecJson = SillyTavernCardCodec.encode(card, imported.specVersion, includeSecrets = true, includeAppOverrides = true),
                createdAt = clock(), updatedAt = clock(),
            )
            val stored = saveCharacterRow(if (portrait == null) row else row.withPortraitManifest(StoryPortraitManifest(default = portrait)))
            val bookId = card.characterBook?.takeIf { embed }?.let {
                saveLorebook(it.copy(name = it.name ?: "${card.name}世界书")).id
            }
            StoryCharacterImport(stored, bookId, imported.diagnostics)
        }

    suspend fun exportCharacterJson(
        id: String, version: CardSpecVersion = CardSpecVersion.V3, includeSecrets: Boolean = false,
    ): String = SillyTavernCardCodec.encode(exportable(requireNotNull(cards.getById(id))), version, includeSecrets)

    suspend fun exportCharacterPng(id: String, includeSecrets: Boolean = false): ByteArray {
        val card = requireNotNull(cards.getById(id))
        val avatar = card.avatarPath?.let { avatars.readAsPng(it) } ?: EMPTY_AVATAR_PNG
        return withContext(Dispatchers.IO) {
            SillyTavernPngCodec.writeCardToPng(avatar, exportable(card), includeSecrets)
        }
    }

    private fun exportable(row: CharacterCardEntity): ExportableCharacterCard {
        val raw = StoryJson.decode(row.rawSpecJson).storyObject()
        val original = if (raw?.containsKey("spec") == true && raw.containsKey("data")) {
            SillyTavernCardCodec.decode(row.rawSpecJson).card
        } else ExportableCharacterCard(row.name, rawSpecJson = raw ?: EmptyStoryObject)
        return original.copy(
            name = row.name, description = row.description, personality = row.personality, scenario = row.scenario,
            firstMessage = row.firstMessage, alternateGreetings = StoryJson.decode(row.alternateGreetingsJson).storyStrings().orEmpty(),
            messageExample = row.messageExamples, systemPrompt = row.systemPrompt, postHistoryInstructions = row.postHistoryInstructions,
            tags = StoryJson.decode(row.tagsJson).storyStrings().orEmpty(),
            introduction = row.descriptionShort.takeIf(String::isNotBlank), secretNotes = row.secretNotes.takeIf(String::isNotBlank),
            rawExtensionsJson = JsonObject((StoryJson.decode(row.rawExtensionsJson).storyObject() ?: EmptyStoryObject) - STORY_PORTRAIT_EXTENSION),
        )
    }

    suspend fun importCharacterFromAgent(agent: AgentEntity): CharacterCardEntity = withContext(NonCancellable) {
        val snapshot = buildGuestParticipantSnapshot(agent)
        try {
            saveCharacter(CharacterCardEntity(
                id = storyId(), name = snapshot.name, avatarPath = snapshot.avatarPath, description = snapshot.description,
                systemPrompt = snapshot.prompt, modelId = snapshot.modelId, samplingJson = snapshot.samplingJson,
                rawSpecJson = buildJsonObject {
                    put("avatarIcon", agent.icon)
                    put("avatarColor", agent.color)
                }.toString(), createdAt = clock(), updatedAt = clock(),
            ))
        } catch (error: Exception) {
            snapshot.avatarPath?.let { runCatching { avatars.discard(it) } }
            throw error
        }
    }

    suspend fun buildGuestParticipantSnapshot(agent: AgentEntity): StoryParticipantDraft = StoryParticipantDraft(
        name = agent.name, sourceAgentId = agent.id, avatarPath = avatars.copyLocal(agent.avatarPath),
        description = agent.description, prompt = agent.systemPrompt, modelId = agent.model.takeIf(String::isNotBlank),
        samplingJson = agent.storySampling(), avatarIcon = agent.icon, avatarColor = agent.color,
    )

    suspend fun buildCharacterParticipantSnapshot(id: String, kind: StoryActorKind = StoryActorKind.CHARACTER): StoryParticipantDraft {
        val card = requireNotNull(cards.getById(id))
        val raw = StoryJson.decode(card.rawSpecJson).storyObject()
        return StoryParticipantDraft(
            name = card.name, kind = kind, characterCardId = card.id, avatarPath = card.avatarPath,
            description = card.description, personality = card.personality, scenario = card.scenario,
            messageExamples = card.messageExamples, postHistoryInstructions = card.postHistoryInstructions,
            prompt = card.systemPrompt, secretNotes = card.secretNotes, modelId = card.modelId,
            samplingJson = card.samplingJson, speechModelId = card.speechModelId, voiceId = card.voiceId,
            avatarIcon = raw?.get("avatarIcon").storyString(), avatarColor = raw?.get("avatarColor").storyString(),
            portraitManifest = card.portraitManifest(),
        )
    }

    suspend fun getPersona(id: String): PlayerPersonaEntity? = personas.getById(id)
    suspend fun getDefaultPersona(): PlayerPersonaEntity? = personas.getDefault()
    fun observePersonas(): Flow<List<PlayerPersonaEntity>> = personas.observeAll()
    suspend fun deletePersona(id: String): Int = changePortraitReferences {
        releaseAvatar(personas.getById(id)?.avatarPath)
        personas.delete(id)
    }

    suspend fun savePersona(persona: PlayerPersonaEntity): PlayerPersonaEntity = changePortraitReferences {
        savePersonaWithAvatar(persona, personas.getById(persona.id)?.avatarPath)
    }

    suspend fun updatePersonaAvatar(personaId: String, imageBytes: ByteArray?): PlayerPersonaEntity =
        changePortraitReferences {
            val persona = requireNotNull(personas.getById(personaId)) { "玩家人设不存在" }
            savePersonaWithAvatar(persona.copy(avatarPath = stageAvatar(imageBytes)), persona.avatarPath)
        }

    private suspend fun savePersonaWithAvatar(persona: PlayerPersonaEntity, previousPath: String?): PlayerPersonaEntity {
        require(persona.name.isNotBlank())
        val changed = previousPath != persona.avatarPath
        if (changed) validateAvatarPath(persona.avatarPath)
        val saved = persona.copy(updatedAt = clock()).also { personas.save(it) }
        if (changed) {
            releaseAvatar(previousPath)
            rooms.syncPlayerAvatar(persona.id, previousPath, saved.avatarPath, saved.updatedAt)
        }
        return saved
    }

    suspend fun setDefaultPersona(id: String?) = changePortraitReferences {
        val persona = if (id == null) personas.getDefault() else requireNotNull(personas.getById(id))
        if (persona != null) savePersona(persona.copy(defaultSlot = if (id == null) null else 1))
    }

    suspend fun getLorebook(id: String): CatalogLorebook? = db.withTransaction {
        val row = books.getById(id) ?: return@withTransaction null
        val entries = books.getEntries(id)
        CatalogLorebook(id, row.toBook(entries), entries)
    }

    fun observeLorebooks(): Flow<List<LorebookEntity>> = books.observeAll()
    suspend fun deleteLorebook(id: String): Int = books.delete(id)

    /** 新建时分配本地词条 ID。替换既有书时仅复用该书已拥有的 ID。 */
    suspend fun saveLorebook(book: Lorebook, id: String? = null): CatalogLorebook = db.withTransaction {
        val old = id?.let { requireNotNull(books.getById(it)) }
        val bookId = id ?: storyId()
        require(book.entries.map { it.id }.toSet().size == book.entries.size) { "世界书词条 ID 重复" }
        val existing = if (old == null) emptySet() else books.getEntries(bookId).map { it.id }.toSet()
        val rows = book.entries.map { it.toEntity(bookId, if (it.id in existing) it.id else storyId()) }
        books.save(LorebookEntity(
            bookId, book.name ?: "世界书", book.description.orEmpty(), book.scanDepth ?: 20,
            semanticEnabled = old?.semanticEnabled ?: false, semanticTokenBudget = old?.semanticTokenBudget ?: 0,
            rawExtensionsJson = book.rawExtensionsJson.toString(), rawSpecJson = book.rawSpecJson.toString(),
            createdAt = old?.createdAt ?: clock(), updatedAt = clock(),
        ))
        books.saveEntries(rows)
        val retained = rows.map { it.id }.toSet()
        (existing - retained).forEach { books.deleteEntry(bookId, it) }
        requireNotNull(getLorebook(bookId))
    }

    suspend fun saveLoreEntry(bookId: String, entry: LorebookEntryEntity): LorebookEntryEntity = db.withTransaction {
        val book = requireNotNull(books.getById(bookId))
        require(entry.lorebookId == bookId && books.getEntries(bookId).any { it.id == entry.id })
        validateLoreEntry(entry)
        books.saveEntries(listOf(entry))
        books.save(book.copy(updatedAt = clock()))
        entry
    }

    suspend fun addLoreEntry(bookId: String, entry: LorebookEntry): LorebookEntryEntity = db.withTransaction {
        val book = requireNotNull(books.getById(bookId))
        val row = entry.toEntity(bookId, storyId())
        books.saveEntries(listOf(row))
        books.save(book.copy(updatedAt = clock()))
        row
    }

    suspend fun deleteLoreEntry(bookId: String, id: String): Int = db.withTransaction {
        val removed = books.deleteEntry(bookId, id)
        if (removed > 0) books.getById(bookId)?.let { books.save(it.copy(updatedAt = clock())) }
        removed
    }

    suspend fun importLorebook(json: String): CatalogLorebook = saveLorebook(LorebookCodec.decode(json))

    suspend fun exportLorebook(id: String, format: LorebookFormat = LorebookFormat.WORLD_INFO_OBJECT): String =
        LorebookCodec.encode(requireNotNull(getLorebook(id)).book, format)

    suspend fun bindLorebook(sessionId: String, bookId: String): SessionLorebookEntity = db.withTransaction {
        val room = requireNotNull(rooms.getRoom(sessionId))
        val order = (rooms.getLorebookBindings(sessionId).maxOfOrNull { it.sortIndex } ?: -1) + 1
        createBinding(sessionId, bookId, order).also { rooms.updateRoom(room.withPolicyChange(clock())) }
    }.also { loreIndex?.ensureIndexed(sessionId, restart = true) }

    internal suspend fun createBinding(sessionId: String, bookId: String, order: Int): SessionLorebookEntity =
        snapshotLorebook(SessionLorebookEntity(storyId(), sessionId, bookId, order, 1, "{}", "{}", clock(), clock()))
            .also { rooms.saveLorebookBinding(it) }

    suspend fun refreshLorebookBinding(sessionId: String, bindingId: String): SessionLorebookEntity = db.withTransaction {
        val room = requireNotNull(rooms.getRoom(sessionId))
        val binding = rooms.getLorebookBindings(sessionId).first { it.id == bindingId }
        val updated = snapshotLorebook(binding.copy(bindingRevision = binding.bindingRevision + 1, updatedAt = clock()))
        rooms.saveLorebookBinding(updated)
        rooms.deleteOtherLoreEmbeddingRevisions(bindingId, updated.bindingRevision)
        rooms.updateRoom(room.withPolicyChange(clock()))
        updated
    }.also { loreIndex?.ensureIndexed(sessionId, restart = true) }

    suspend fun unbindLorebook(sessionId: String, bindingId: String): Int = db.withTransaction {
        val room = requireNotNull(rooms.getRoom(sessionId))
        rooms.deleteLorebookBinding(sessionId, bindingId).also {
            if (it > 0) rooms.updateRoom(room.withPolicyChange(clock()))
        }
    }.also {
        if (it > 0) {
            loreIndex?.cancelSession(sessionId)
            loreIndex?.ensureIndexed(sessionId)
        }
    }

    private suspend fun snapshotLorebook(binding: SessionLorebookEntity): SessionLorebookEntity {
        val bookId = requireNotNull(binding.sourceLorebookId) { "原世界书已删除，无法刷新" }
        val book = requireNotNull(getLorebook(bookId)).book
        val participants = rooms.getParticipants(binding.sessionId).filter { !it.snapshot().retired }
        val seatIds = participants.map { it.id }.toSet()
        val byCard = participants.filter { it.characterCardId != null }.groupBy { it.characterCardId }
        val acl = buildJsonObject {
            book.entries.forEach { entry ->
                val roles = entry.visibleRoles
                if (roles == null) {
                    put(entry.id, JsonNull)
                } else {
                    val resolved = roles.map { role ->
                        when {
                            role in setOf("PLAYER", "GM") -> listOf(role)
                            role.startsWith("card:") && StoryVisibilityCodec.isParticipantId(role.removePrefix("card:")) ->
                                byCard[role.removePrefix("card:")].orEmpty().map { it.id }
                            else -> emptyList()
                        }
                    }
                    val encoded = if (resolved.isEmpty() || resolved.any { it.isEmpty() }) JsonArray(emptyList())
                    else Json.parseToJsonElement(requireNotNull(StoryVisibilityCodec.encode(resolved.flatten(), seatIds)))
                    put(entry.id, encoded)
                }
            }
        }
        val snapshot = book.copy(entries = book.entries.map { entry ->
            if (acl[entry.id] == JsonArray(emptyList())) entry.copy(enabled = false) else entry
        })
        return binding.copy(bookSnapshotJson = LorebookCodec.encode(snapshot), entryAclMapJson = acl.toString())
    }

    private companion object {
        val EMPTY_AVATAR_PNG: ByteArray = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR4nGNgYAAAAAMAAbitOmMAAAAASUVORK5CYII=",
        )
    }
}

internal fun storyId(): String = UUID.randomUUID().toString()
internal fun StoryRoomEntity.withPolicyChange(at: Long) = copy(policyRevision = policyRevision + 1, updatedAt = at)

private fun validateLoreEntry(row: LorebookEntryEntity) {
    row.toEntry()
}

private fun LorebookEntry.toEntity(bookId: String, localId: String) = LorebookEntryEntity(
    localId, bookId, name.orEmpty(), content, enabled, constant, selective, secondaryLogic.name,
    primaryKeys.storyJsonArray().toString(), secondaryKeys.storyJsonArray().toString(),
    buildJsonObject {
        put("caseSensitive", caseSensitive)
        put("matchWholeWords", matchWholeWords)
    }.toString(), scanDepth, priority, insertionOrder, insertionPosition.name, visibleRoles?.storyJsonArray()?.toString(),
    rawExtensionsJson.toString(), rawSpecJson.toString(),
)

private fun LorebookEntryEntity.toEntry(): LorebookEntry {
    val options = requireNotNull(StoryJson.decode(matchOptionsJson).storyObject())
    return LorebookEntry(
        id, name, content, enabled, constant, selective, SecondaryLogic.valueOf(secondaryLogic),
        requireNotNull(StoryJson.decode(primaryKeysJson).storyStrings()), requireNotNull(StoryJson.decode(secondaryKeysJson).storyStrings()),
        options["caseSensitive"].storyBoolean() ?: false, options["matchWholeWords"].storyBoolean() ?: false,
        scanDepth, priority, insertionOrder, LoreInsertionPosition.valueOf(insertionPosition),
        visibleRolesJson?.let { requireNotNull(StoryJson.decode(it).storyStrings()) },
        rawExtensionsJson = requireNotNull(StoryJson.decode(rawExtensionsJson).storyObject()),
        rawSpecJson = requireNotNull(StoryJson.decode(rawSpecJson).storyObject()),
    )
}

private fun LorebookEntity.toBook(entries: List<LorebookEntryEntity>) = Lorebook(
    entries.map { it.toEntry() }, name, description, scanDepth,
    requireNotNull(StoryJson.decode(rawExtensionsJson).storyObject()),
    requireNotNull(StoryJson.decode(rawSpecJson).storyObject()),
)

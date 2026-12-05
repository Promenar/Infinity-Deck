package com.promenar.infinity.data.story.catalog

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.story.interop.*
import com.promenar.infinity.data.story.lore.*
import com.promenar.infinity.data.story.storage.*
import java.io.File
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

class StoryCatalogRepository(
    private val db: InfinityDatabase,
    avatarDirectory: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val cards = db.characterCardDao()
    private val personas = db.playerPersonaDao()
    private val books = db.lorebookDao()
    private val rooms = db.storyRoomDao()
    private val avatars = StoryAvatarStore(avatarDirectory)

    suspend fun getCharacter(id: String): CharacterCardEntity? = cards.getById(id)

    suspend fun saveCharacter(card: CharacterCardEntity): CharacterCardEntity {
        require(card.name.isNotBlank())
        requireNotNull(StoryJson.decode(card.tagsJson).storyStrings())
        requireNotNull(StoryJson.decode(card.alternateGreetingsJson).storyStrings())
        return card.copy(updatedAt = clock()).also { cards.save(it) }
    }

    suspend fun copyCharacter(id: String, name: String? = null): CharacterCardEntity = db.withTransaction {
        val original = requireNotNull(cards.getById(id))
        saveCharacter(original.copy(id = storyId(), name = name ?: original.name, createdAt = clock()))
    }

    suspend fun deleteCharacter(id: String): Int = cards.delete(id)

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

    suspend fun importCharacterPng(png: ByteArray, importEmbeddedLorebook: Boolean = false): StoryCharacterImport {
        require(png.size <= 32 * 1024 * 1024) { "PNG 大小超出剧场头像限制" }
        val source = png.copyOf()
        val imported = withContext(Dispatchers.IO) { SillyTavernPngCodec.readCardFromPng(source) }
        return withContext(NonCancellable) {
            val avatar = avatars.saveImported(source)
            try {
                importCard(imported, importEmbeddedLorebook, avatar)
            } catch (error: Exception) {
                runCatching { avatars.discard(avatar) }
                throw error
            }
        }
    }

    private suspend fun importCard(imported: ImportedCharacterCard, embed: Boolean, avatar: String?): StoryCharacterImport =
        db.withTransaction {
            val card = imported.card
            val overrides = card.modelOverride.storyObject()
            val tts = card.ttsOverride.storyObject()
            val stored = saveCharacter(CharacterCardEntity(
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
            ))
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
            rawExtensionsJson = StoryJson.decode(row.rawExtensionsJson).storyObject() ?: EmptyStoryObject,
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
        )
    }

    suspend fun getPersona(id: String): PlayerPersonaEntity? = personas.getById(id)
    suspend fun getDefaultPersona(): PlayerPersonaEntity? = personas.getDefault()
    fun observePersonas(): Flow<List<PlayerPersonaEntity>> = personas.observeAll()
    suspend fun deletePersona(id: String): Int = personas.delete(id)

    suspend fun savePersona(persona: PlayerPersonaEntity): PlayerPersonaEntity {
        require(persona.name.isNotBlank())
        return persona.copy(updatedAt = clock()).also { personas.save(it) }
    }

    suspend fun setDefaultPersona(id: String?) = db.withTransaction {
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
    }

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
    }

    suspend fun unbindLorebook(sessionId: String, bindingId: String): Int = db.withTransaction {
        val room = requireNotNull(rooms.getRoom(sessionId))
        rooms.deleteLorebookBinding(sessionId, bindingId).also {
            if (it > 0) rooms.updateRoom(room.withPolicyChange(clock()))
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

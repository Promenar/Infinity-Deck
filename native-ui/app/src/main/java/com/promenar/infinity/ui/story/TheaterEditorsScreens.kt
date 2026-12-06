package com.promenar.infinity.ui.story

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.R
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.effectiveMediaSettings
import com.promenar.infinity.data.story.catalog.StoryAvatarStore
import com.promenar.infinity.data.story.catalog.storyId
import com.promenar.infinity.data.story.interop.CardSpecVersion
import com.promenar.infinity.data.story.lore.Lorebook
import com.promenar.infinity.data.story.lore.LorebookEntry
import com.promenar.infinity.data.story.lore.LorebookFormat
import com.promenar.infinity.data.story.storage.CharacterCardEntity
import com.promenar.infinity.data.story.storage.PlayerPersonaEntity
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.ui.common.BettboxListGroup
import com.promenar.infinity.ui.common.InfinityBottomSheet
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.chat.resolveModelDisplayName
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityIconButton
import com.promenar.infinity.ui.common.InfinityInlineStepper
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.InfinitySheetHeight
import com.promenar.infinity.ui.common.InfinityTextField
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

@Composable
internal fun TheaterCharacterEditorScreen(
    cardId: String?,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.applicationContext as InfinityApplication
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val avatarStore = remember(app) { StoryAvatarStore(File(app.filesDir, "avatars")) }
    val providerModels by ProviderManager.getInstance().providerModels.collectAsState()

    var loaded by remember(cardId) { mutableStateOf<CharacterCardEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var shortDesc by remember { mutableStateOf("") }
    var avatarPath by remember { mutableStateOf<String?>(null) }
    var description by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("") }
    var scenario by remember { mutableStateOf("") }
    var firstMessage by remember { mutableStateOf("") }
    var examples by remember { mutableStateOf("") }
    var systemPrompt by remember { mutableStateOf("") }
    var postHistory by remember { mutableStateOf("") }
    var secretNotes by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var modelId by remember { mutableStateOf<String?>(null) }
    var speechModelId by remember { mutableStateOf<String?>(null) }
    var voiceId by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    var showModelPicker by remember { mutableStateOf(false) }
    var showSpeechPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(cardId) {
        if (cardId != null) {
            val row = withContext(Dispatchers.IO) { app.storyCatalogRepository.getCharacter(cardId) }
            if (row != null) {
                loaded = row
                name = row.name
                shortDesc = row.descriptionShort
                avatarPath = row.avatarPath
                description = row.description
                personality = row.personality
                scenario = row.scenario
                firstMessage = row.firstMessage
                examples = row.messageExamples
                systemPrompt = row.systemPrompt
                postHistory = row.postHistoryInstructions
                secretNotes = row.secretNotes
                tagsText = parseCardTags(row.tagsJson).joinToString(", ")
                modelId = row.modelId
                speechModelId = row.speechModelId
                voiceId = row.voiceId.orEmpty()
            }
        }
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("无法读取图片")
                    avatarStore.saveImported(bytes)
                }
            }.onSuccess { savedPath ->
                avatarPath = savedPath
            }.onFailure { err ->
                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
            }
        }
    }

    val exportPngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bytes = pendingExportBytes ?: return@rememberLauncherForActivityResult
        pendingExportBytes = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入文件")
                }
            }.onSuccess {
                notice?.show(InfinityNoticeSeverity.SUCCESS, resources.getString(R.string.theater_export_success, name))
            }.onFailure { err ->
                notice?.show(InfinityNoticeSeverity.ERROR, resources.getString(R.string.theater_export_failed, err.message ?: ""))
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val bytes = pendingExportBytes ?: return@rememberLauncherForActivityResult
        pendingExportBytes = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入文件")
                }
            }.onSuccess {
                notice?.show(InfinityNoticeSeverity.SUCCESS, resources.getString(R.string.theater_export_success, name))
            }.onFailure { err ->
                notice?.show(InfinityNoticeSeverity.ERROR, resources.getString(R.string.theater_export_failed, err.message ?: ""))
            }
        }
    }

    val chatModels = remember(providerModels) {
        providerModels.filter { it.enabled && it.effectiveMediaSettings() == null }
    }
    val speechModels = remember(providerModels) {
        providerModels.filter { it.enabled && it.effectiveMediaSettings()?.group == MediaGroup.SPEECH }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityIconButton(onClick = onNavigateBack, contentDescription = stringResource(R.string.common_cd_back)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text(
                text = stringResource(
                    if (cardId == null) R.string.theater_editor_character_new else R.string.theater_editor_character_edit,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (loaded != null) {
                InfinityIconButton(
                    onClick = { showDeleteConfirm = true },
                    contentDescription = stringResource(R.string.theater_action_delete),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TheaterActorAvatar(
                    name = name.ifBlank { "?" },
                    avatarPath = avatarPath,
                    seed = loaded?.id ?: name,
                    size = 56.dp,
                )
                InfinityButton(
                    text = stringResource(R.string.theater_pick_avatar),
                    onClick = { pickImage.launch("image/*") },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Image,
                )
            }

            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.theater_field_name)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = shortDesc,
                onValueChange = { shortDesc = it },
                label = { Text(stringResource(R.string.theater_field_short_desc)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text(stringResource(R.string.theater_field_tags)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.theater_field_description)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = personality,
                onValueChange = { personality = it },
                label = { Text(stringResource(R.string.theater_field_personality)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = scenario,
                onValueChange = { scenario = it },
                label = { Text(stringResource(R.string.theater_field_scenario)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = firstMessage,
                onValueChange = { firstMessage = it },
                label = { Text(stringResource(R.string.theater_field_first_message)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = examples,
                onValueChange = { examples = it },
                label = { Text(stringResource(R.string.theater_field_examples)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                label = { Text(stringResource(R.string.theater_field_system_prompt)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = postHistory,
                onValueChange = { postHistory = it },
                label = { Text(stringResource(R.string.theater_field_post_history)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = InfinityShapeTokens.Large,
                color = domain.warning.copy(alpha = 0.08f),
                border = BorderStroke(0.75.dp, domain.warning.copy(alpha = 0.35f)),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = domain.warning, modifier = Modifier.size(15.dp))
                        Text(
                            text = stringResource(R.string.theater_field_secret_notes),
                            style = MaterialTheme.typography.labelMedium,
                            color = domain.warning,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    InfinityTextField(
                        value = secretNotes,
                        onValueChange = { secretNotes = it },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            InfinitySettingsSection(title = stringResource(R.string.theater_section_model_voice), bottomSpacing = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { showModelPicker = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.theater_field_model_override), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = chatModels.firstOrNull { it.id == modelId }?.name
                            ?: modelId?.let { resolveModelDisplayName(it, providerModels) }?.takeIf(String::isNotBlank)
                            ?: stringResource(R.string.theater_field_model_default),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                InfinityGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { showSpeechPicker = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.theater_field_speech_model), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = speechModels.firstOrNull { it.id == speechModelId }?.name
                            ?: speechModelId?.let { resolveModelDisplayName(it, providerModels) }?.takeIf(String::isNotBlank)
                            ?: stringResource(R.string.theater_field_speech_default),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                InfinityGroupDivider()
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    InfinityTextField(
                        value = voiceId,
                        onValueChange = { voiceId = it },
                        label = { Text(stringResource(R.string.theater_field_voice_id)) },
                        singleLine = true,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (loaded != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfinityButton(
                        text = stringResource(R.string.theater_export_png),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        app.storyCatalogRepository.exportCharacterPng(loaded!!.id, includeSecrets = false)
                                    }
                                }.onSuccess { bytes ->
                                    pendingExportBytes = bytes
                                    exportPngLauncher.launch("${name.ifBlank { "character" }}.png")
                                }.onFailure { err ->
                                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                                }
                            }
                        },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                    )
                    InfinityButton(
                        text = stringResource(R.string.theater_export_json),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        app.storyCatalogRepository.exportCharacterJson(loaded!!.id, CardSpecVersion.V3, includeSecrets = false)
                                            .toByteArray(Charsets.UTF_8)
                                    }
                                }.onSuccess { bytes ->
                                    pendingExportBytes = bytes
                                    exportJsonLauncher.launch("${name.ifBlank { "character" }}.json")
                                }.onFailure { err ->
                                    notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                                }
                            }
                        },
                        variant = InfinityButtonVariant.Surface,
                        size = InfinityButtonSize.Compact,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            InfinityButton(
                text = stringResource(R.string.theater_action_save),
                onClick = {
                    if (saving || name.isBlank()) return@InfinityButton
                    saving = true
                    val tags = tagsText.split(',', '，').map(String::trim).filter(String::isNotEmpty).distinct()
                    val now = System.currentTimeMillis()
                    val existing = loaded
                    val entity = (existing ?: CharacterCardEntity(
                        id = storyId(),
                        name = name.trim(),
                        createdAt = now,
                        updatedAt = now,
                    )).copy(
                        name = name.trim(),
                        descriptionShort = shortDesc.trim(),
                        avatarPath = avatarPath,
                        description = description,
                        personality = personality,
                        scenario = scenario,
                        firstMessage = firstMessage,
                        messageExamples = examples,
                        systemPrompt = systemPrompt,
                        postHistoryInstructions = postHistory,
                        secretNotes = secretNotes,
                        tagsJson = JsonArray(tags.map(::JsonPrimitive)).toString(),
                        modelId = modelId?.takeIf(String::isNotBlank),
                        speechModelId = speechModelId?.takeIf(String::isNotBlank),
                        voiceId = voiceId.trim().takeIf(String::isNotBlank),
                    )
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) { app.storyCatalogRepository.saveCharacter(entity) }
                        }.onSuccess {
                            saving = false
                            onNavigateBack()
                        }.onFailure { err ->
                            saving = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                        }
                    }
                },
                enabled = name.isNotBlank() && !saving,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                icon = Icons.Rounded.Check,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    InfinityBottomSheet(
        show = showModelPicker,
        onDismiss = { showModelPicker = false },
        title = stringResource(R.string.theater_field_model_override),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityButton(
                text = stringResource(R.string.theater_field_model_default),
                onClick = { modelId = null; showModelPicker = false },
                variant = if (modelId == null) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.fillMaxWidth(),
            )
            chatModels.forEach { m ->
                InfinityButton(
                    text = m.name,
                    onClick = { modelId = m.id; showModelPicker = false },
                    variant = if (modelId == m.id) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    InfinityBottomSheet(
        show = showSpeechPicker,
        onDismiss = { showSpeechPicker = false },
        title = stringResource(R.string.theater_field_speech_model),
        height = InfinitySheetHeight.Content,
        scrollContent = true,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfinityButton(
                text = stringResource(R.string.theater_field_speech_default),
                onClick = { speechModelId = null; showSpeechPicker = false },
                variant = if (speechModelId == null) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                size = InfinityButtonSize.Compact,
                modifier = Modifier.fillMaxWidth(),
            )
            speechModels.forEach { m ->
                InfinityButton(
                    text = m.name,
                    onClick = { speechModelId = m.id; showSpeechPicker = false },
                    variant = if (speechModelId == m.id) InfinityButtonVariant.AccentSurface else InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDeleteConfirm && loaded != null) {
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_delete_character_title),
            message = stringResource(R.string.theater_delete_character_message),
            confirmText = stringResource(R.string.theater_action_delete),
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { app.storyCatalogRepository.deleteCharacter(loaded!!.id) }
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }
}

@Composable
internal fun TheaterPersonaEditorScreen(
    personaId: String?,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.applicationContext as InfinityApplication
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme
    val avatarStore = remember(app) { StoryAvatarStore(File(app.filesDir, "avatars")) }

    var loaded by remember(personaId) { mutableStateOf<PlayerPersonaEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var avatarPath by remember { mutableStateOf<String?>(null) }
    var description by remember { mutableStateOf("") }
    var secretNotes by remember { mutableStateOf("") }
    var isDefault by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(personaId) {
        if (personaId != null) {
            val row = withContext(Dispatchers.IO) { app.storyCatalogRepository.getPersona(personaId) }
            if (row != null) {
                loaded = row
                name = row.name
                avatarPath = row.avatarPath
                description = row.description
                secretNotes = row.secretNotes
                isDefault = row.defaultSlot == 1
            }
        }
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("无法读取图片")
                    avatarStore.saveImported(bytes)
                }
            }.onSuccess { avatarPath = it }
                .onFailure { notice?.show(InfinityNoticeSeverity.ERROR, it.message ?: it.javaClass.simpleName) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityIconButton(onClick = onNavigateBack, contentDescription = stringResource(R.string.common_cd_back)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text(
                text = stringResource(
                    if (personaId == null) R.string.theater_editor_persona_new else R.string.theater_editor_persona_edit,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (loaded != null) {
                InfinityIconButton(
                    onClick = { showDeleteConfirm = true },
                    contentDescription = stringResource(R.string.theater_action_delete),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TheaterActorAvatar(name = name.ifBlank { "?" }, avatarPath = avatarPath, seed = loaded?.id ?: name, size = 56.dp)
                InfinityButton(
                    text = stringResource(R.string.theater_pick_avatar),
                    onClick = { pickImage.launch("image/*") },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Image,
                )
            }
            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.theater_field_name)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.theater_field_description)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = secretNotes,
                onValueChange = { secretNotes = it },
                label = { Text(stringResource(R.string.theater_field_secret_notes)) },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.theater_field_default_persona), style = MaterialTheme.typography.titleSmall)
                    Switch(checked = isDefault, onCheckedChange = { isDefault = it })
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            InfinityButton(
                text = stringResource(R.string.theater_action_save),
                onClick = {
                    if (saving || name.isBlank()) return@InfinityButton
                    saving = true
                    val now = System.currentTimeMillis()
                    val targetId = loaded?.id ?: storyId()
                    val row = (loaded ?: PlayerPersonaEntity(
                        id = targetId,
                        name = name.trim(),
                        createdAt = now,
                        updatedAt = now,
                    )).copy(
                        name = name.trim(),
                        avatarPath = avatarPath,
                        description = description,
                        secretNotes = secretNotes,
                    )
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                app.storyCatalogRepository.savePersona(row)
                                if (isDefault) app.storyCatalogRepository.setDefaultPersona(targetId)
                                else if (loaded?.defaultSlot == 1) app.storyCatalogRepository.setDefaultPersona(null)
                            }
                        }.onSuccess {
                            saving = false
                            onNavigateBack()
                        }.onFailure { err ->
                            saving = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                        }
                    }
                },
                enabled = name.isNotBlank() && !saving,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                icon = Icons.Rounded.Check,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showDeleteConfirm && loaded != null) {
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_delete_persona_title),
            message = stringResource(R.string.theater_delete_persona_message),
            confirmText = stringResource(R.string.theater_action_delete),
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { app.storyCatalogRepository.deletePersona(loaded!!.id) }
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }
}

@Composable
internal fun TheaterLorebookEditorScreen(
    bookId: String?,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val app = context.applicationContext as InfinityApplication
    val scope = rememberCoroutineScope()
    val notice = LocalInfinityNoticeController.current
    val scheme = MaterialTheme.colorScheme

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var scanDepth by remember { mutableIntStateOf(20) }
    val entries = remember { mutableStateListOf<LorebookEntry>() }
    var saving by remember { mutableStateOf(false) }
    var editingEntryIndex by remember { mutableStateOf<Int?>(null) }
    var addingEntry by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bookId) {
        if (bookId != null) {
            val loaded = withContext(Dispatchers.IO) { app.storyCatalogRepository.getLorebook(bookId) }
            if (loaded != null) {
                name = loaded.book.name.orEmpty()
                description = loaded.book.description.orEmpty()
                scanDepth = loaded.book.scanDepth ?: 20
                entries.clear()
                entries.addAll(loaded.book.entries)
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = pendingExportJson ?: return@rememberLauncherForActivityResult
        pendingExportJson = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: error("无法写入文件")
                }
            }.onSuccess {
                notice?.show(InfinityNoticeSeverity.SUCCESS, resources.getString(R.string.theater_export_success, name))
            }.onFailure { err ->
                notice?.show(InfinityNoticeSeverity.ERROR, resources.getString(R.string.theater_export_failed, err.message ?: ""))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            InfinityIconButton(onClick = onNavigateBack, contentDescription = stringResource(R.string.common_cd_back)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            }
            Text(
                text = stringResource(
                    if (bookId == null) R.string.theater_editor_lorebook_new else R.string.theater_editor_lorebook_edit,
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (bookId != null) {
                InfinityIconButton(
                    onClick = {
                        scope.launch {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    app.storyCatalogRepository.exportLorebook(bookId, LorebookFormat.WORLD_INFO_OBJECT)
                                }
                            }.onSuccess { json ->
                                pendingExportJson = json
                                exportJsonLauncher.launch("${name.ifBlank { "lorebook" }}.json")
                            }.onFailure { err ->
                                notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                            }
                        }
                    },
                    contentDescription = stringResource(R.string.theater_export_json),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                }
                InfinityIconButton(
                    onClick = { showDeleteConfirm = true },
                    contentDescription = stringResource(R.string.theater_action_delete),
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null)
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfinityTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.theater_field_name)) },
                singleLine = true,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            InfinityTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.theater_field_short_desc)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            BettboxListGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.theater_field_scan_depth), style = MaterialTheme.typography.titleSmall)
                    InfinityInlineStepper(
                        title = stringResource(R.string.theater_field_scan_depth),
                        value = scanDepth.toString(),
                        onDecrease = { if (scanDepth > 2) scanDepth -= 2 },
                        onIncrease = { if (scanDepth < 60) scanDepth += 2 },
                        canDecrease = scanDepth > 2,
                        canIncrease = scanDepth < 60,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.theater_lore_entries_title, entries.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                InfinityButton(
                    text = stringResource(R.string.theater_lore_add_entry),
                    onClick = { addingEntry = true },
                    variant = InfinityButtonVariant.Surface,
                    size = InfinityButtonSize.Compact,
                    icon = Icons.Rounded.Add,
                )
            }

            if (entries.isNotEmpty()) {
                BettboxListGroup {
                    entries.forEachIndexed { idx, entry ->
                        if (idx > 0) InfinityGroupDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { editingEntryIndex = idx }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = entry.name?.takeIf(String::isNotBlank) ?: entry.primaryKeys.firstOrNull() ?: "#${idx + 1}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (entry.constant) {
                                        TheaterTagBadge(text = stringResource(R.string.theater_lore_entry_constant))
                                    }
                                    if (!entry.visibleRoles.isNullOrEmpty()) {
                                        TheaterTagBadge(
                                            text = entry.visibleRoles.joinToString("/"),
                                            accent = MaterialTheme.infinityDomainColors.warning,
                                            icon = Icons.Rounded.Lock,
                                        )
                                    }
                                }
                                Text(
                                    text = entry.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            InfinityIconButton(
                                onClick = { entries.removeAt(idx) },
                                contentDescription = stringResource(R.string.theater_action_delete),
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            InfinityButton(
                text = stringResource(R.string.theater_action_save),
                onClick = {
                    if (saving || name.isBlank()) return@InfinityButton
                    saving = true
                    val book = Lorebook(
                        name = name.trim(),
                        description = description.trim(),
                        scanDepth = scanDepth,
                        entries = entries.toList(),
                    )
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) { app.storyCatalogRepository.saveLorebook(book, id = bookId) }
                        }.onSuccess {
                            saving = false
                            onNavigateBack()
                        }.onFailure { err ->
                            saving = false
                            notice?.show(InfinityNoticeSeverity.ERROR, err.message ?: err.javaClass.simpleName)
                        }
                    }
                },
                enabled = name.isNotBlank() && !saving,
                variant = InfinityButtonVariant.Primary,
                size = InfinityButtonSize.Large,
                icon = Icons.Rounded.Check,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    val entryToEdit = editingEntryIndex?.let { entries.getOrNull(it) }
    if (addingEntry || entryToEdit != null) {
        LoreEntryEditDialog(
            initial = entryToEdit,
            onDismiss = {
                addingEntry = false
                editingEntryIndex = null
            },
            onSave = { updated ->
                val idx = editingEntryIndex
                if (idx != null && idx in entries.indices) entries[idx] = updated
                else entries.add(updated)
                addingEntry = false
                editingEntryIndex = null
            },
        )
    }

    if (showDeleteConfirm && bookId != null) {
        InfinityConfirmDialog(
            title = stringResource(R.string.theater_delete_lorebook_title),
            message = stringResource(R.string.theater_delete_lorebook_message),
            confirmText = stringResource(R.string.theater_action_delete),
            onConfirm = {
                showDeleteConfirm = false
                scope.launch {
                    withContext(Dispatchers.IO) { app.storyCatalogRepository.deleteLorebook(bookId) }
                    onNavigateBack()
                }
            },
            onCancel = { showDeleteConfirm = false },
            isDestructive = true,
        )
    }
}

@Composable
private fun LoreEntryEditDialog(
    initial: LorebookEntry?,
    onDismiss: () -> Unit,
    onSave: (LorebookEntry) -> Unit,
) {
    var title by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var keysText by remember(initial) { mutableStateOf(initial?.primaryKeys.orEmpty().joinToString(", ")) }
    var secondaryText by remember(initial) { mutableStateOf(initial?.secondaryKeys.orEmpty().joinToString(", ")) }
    var content by remember(initial) { mutableStateOf(initial?.content.orEmpty()) }
    var constant by remember(initial) { mutableStateOf(initial?.constant ?: false) }
    var rolesText by remember(initial) { mutableStateOf(initial?.visibleRoles.orEmpty().joinToString(", ")) }

    InfinityConfirmDialog(
        title = stringResource(R.string.theater_lore_add_entry),
        message = "",
        confirmText = stringResource(R.string.theater_action_save),
        confirmEnabled = content.isNotBlank(),
        onConfirm = {
            val keys = keysText.split(',', '，').map(String::trim).filter(String::isNotEmpty)
            val secondary = secondaryText.split(',', '，').map(String::trim).filter(String::isNotEmpty)
            val roles = rolesText.split(',', '，').map(String::trim).filter(String::isNotEmpty).takeIf { it.isNotEmpty() }
            onSave(
                (initial ?: LorebookEntry(id = storyId(), content = content.trim())).copy(
                    name = title.trim().takeIf(String::isNotBlank),
                    primaryKeys = keys,
                    secondaryKeys = secondary,
                    selective = secondary.isNotEmpty(),
                    content = content.trim(),
                    constant = constant,
                    visibleRoles = roles,
                ),
            )
        },
        onCancel = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfinityTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.theater_lore_entry_title)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = keysText,
                    onValueChange = { keysText = it },
                    label = { Text(stringResource(R.string.theater_lore_entry_keys)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = secondaryText,
                    onValueChange = { secondaryText = it },
                    label = { Text(stringResource(R.string.theater_lore_entry_secondary)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfinityTextField(
                    value = rolesText,
                    onValueChange = { rolesText = it },
                    label = { Text(stringResource(R.string.theater_lore_entry_roles)) },
                    singleLine = true,
                    compact = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.theater_lore_entry_constant), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = constant, onCheckedChange = { constant = it })
                }
                InfinityTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.theater_lore_entry_content)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

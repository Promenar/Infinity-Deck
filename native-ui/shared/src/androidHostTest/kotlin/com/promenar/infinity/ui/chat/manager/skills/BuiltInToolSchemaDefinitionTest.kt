package com.promenar.infinity.ui.chat.manager.skills

import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.data.agentconfig.AgentsReadTool
import com.promenar.infinity.data.agentconfig.AgentsWriteTool
import com.promenar.infinity.data.branch.SessionBranchTool
import com.promenar.infinity.data.branch.SessionListTool
import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.data.jobs.BackgroundJobManager
import com.promenar.infinity.data.knowledge.KnowledgeTurnState
import com.promenar.infinity.data.production.ProductionPrevisStore
import com.promenar.infinity.data.rag.FileIndexEventSink
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.data.script.ScriptToolRunner
import com.promenar.infinity.data.skills.InstallApprovedSkillTool
import com.promenar.infinity.data.ssh.SshRuntime
import com.promenar.infinity.domain.repository.IFileOperationRepository
import com.promenar.infinity.domain.repository.IWorkspaceRepository
import com.promenar.infinity.domain.storage.ExternalWorkspaceAccess
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import com.promenar.infinity.startup.startupDiagnosticTools
import com.promenar.infinity.ui.chat.manager.AskUserTool
import com.promenar.infinity.ui.chat.manager.registry.SkillDefinition
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test

/** 内置工具必须通过与执行台账相同的 Schema 定义预检。 */
class BuiltInToolSchemaDefinitionTest {
    private val validator = ToolSchemaValidator()

    private val sources by lazy {
        val nativeUiRoot = com.promenar.infinity.util.findNativeUiRoot()
        buildMap<String, String> {
            com.promenar.infinity.util.sharedPackageRoots(nativeUiRoot).forEach { root ->
                root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                    val rel = file.relativeTo(root).invariantSeparatorsPath
                    putIfAbsent(rel, file.readText())
                }
            }
        }
    }

    private val schemaAssignment = Regex("""\bparametersSchema\s*(?::\s*String\??\s*)?=(?!=)\s*""")
    private val schemaAccessor = Regex("""\b(?:val|var)\s+parametersSchema\b(?:\s*:\s*String\??)?\s*(?:by\b|get\s*\(\s*\))""")
    private val schemaConstructorProperty = Regex("""\b(?:val|var)\s+parametersSchema\s*:\s*String\??\s*[,)]""")
    private val rawString = Regex("\"\"\"(.*?)\"\"\"", RegexOption.DOT_MATCHES_ALL)
    private val objectSchemaStart = Regex("""^\s*\{\s*"type"\s*:\s*"object"""")
    private val literalTrim = Regex("""\s*\.trim(?:Indent|Margin)\(\)""")
    private val expressionSuffix = Regex("""\s*(?:[+.]|\?:)""")

    // 这些文件只接收外部提供的 Schema 数据。
    private val externalSchemaSources = setOf(
        "data/local/db/entity/SkillEntities.kt",
        "ui/chat/manager/registry/McpSkillRegistry.kt",
        "ui/chat/manager/skills/McpSkill.kt",
        "ui/settings/SettingsViewModel.kt",
    )

    @Test
    fun `源码中全部字面量工具 schema 均通过定义预检`() {
        val literals = sources.flatMap { (source, code) ->
            val assigned = schemaAssignment.findAll(code).mapNotNull { staticSchemaAt(code, it.range.last + 1) }
            val standalone = rawString.findAll(code)
                .filter { objectSchemaStart.containsMatchIn(it.groupValues[1]) }
                .mapNotNull { staticSchemaAt(code, it.range.first) }
            (assigned + standalone).distinct().map { source to it }.toList()
        }
        assertWithMessage("扫描到的字面量 Schema 数量").that(literals.size).isAtLeast(20)
        assertValid(literals)
    }

    @Test
    fun `内置工具实际 schema 均通过定义预检且覆盖所有动态定义源文件`() {
        val groups = runtimeSchemas()
        val schemas = groups.flatMap { it.tools }
        val uncovered = sources.filterValues(::hasDynamicSchema).keys -
            groups.flatMap { it.sources }.toSet() - externalSchemaSources

        assertWithMessage("存在动态 Schema 未加入运行时预检的源文件")
            .that(uncovered.sorted()).isEmpty()
        assertWithMessage("运行时预检工具 ID").that(schemas.map { it.id }).containsNoDuplicates()
        println("内置工具运行时 Schema 预检共 ${schemas.size} 项。")
        assertValid(schemas.map { it.id to it.parametersSchema })
    }

    @Test
    fun `精确文本补丁和状态进度字段通过执行门禁`() {
        val workspace = mockk<IWorkspaceRepository>()
        val files = mockk<IFileOperationRepository>()
        val patch = FilePatchSkill(files, workspace)
        val mountedPatch = MountedWorkspaceSkill(patch, mockk(), workspace, files, FileIndexEventSink.None)
        val patchArgs = """{"path":"/notes.txt","expected_sha256":"hash","operations":[{"action":"replace_text","expectedContent":"旧值","newContent":"新值","startLine":200}]}"""
        val definitions = listOf(
            patch to patchArgs,
            mountedPatch to patchArgs,
            StateDefineSkill(mockk()) to """{"title":"进度","fields":[{"key":"progress","label":"进度","type":"meter","value":{"current":1,"max":100}}]}""",
            StateUpdateSkill(mockk()) to """{"operations":[{"key":"progress","op":"set","value":{"current":2,"max":100}}]}""",
        )
        for ((tool, args) in definitions) {
            val result = validator.validate(tool.parametersSchema, Json.parseToJsonElement(args).jsonObject)
            assertWithMessage(tool.id).that(result).isInstanceOf(ToolSchemaValidation.Valid::class.java)
        }
    }

    @Test
    fun `源码门禁识别内联三引号之外的 schema 构造`() {
        val literal = "\"\"\"{\"type\":\"object\"}\"\"\""
        val property = "override val parametersSchema: String"
        assertWithMessage("普通字面量").that(hasDynamicSchema("$property = $literal.trimIndent()")).isFalse()
        for (code in listOf(
            "$property = \"\"\"{\${fields}}\"\"\"",
            "$property = buildJsonObject { }.toString()",
            "$property = $literal.trimIndent() + suffix",
            "$property get() = makeSchema()",
            "class Tool($property, val id: String)",
            "Tool(parametersSchema = makeSchema())",
        )) {
            assertWithMessage(code).that(hasDynamicSchema(code)).isTrue()
        }
    }

    private fun hasDynamicSchema(code: String): Boolean =
        schemaAccessor.containsMatchIn(code) || schemaConstructorProperty.containsMatchIn(code) ||
            schemaAssignment.findAll(code).any { staticSchemaAt(code, it.range.last + 1) == null }

    private fun staticSchemaAt(code: String, start: Int): String? {
        val literal = rawString.matchAt(code, start) ?: return null
        val schema = literal.groupValues[1]
        if ('$' in schema) return null
        val end = literal.range.last + 1
        val trim = literalTrim.matchAt(code, end)
        if (expressionSuffix.matchAt(code, trim?.range?.last?.plus(1) ?: end) != null) return null
        return if (trim?.value?.endsWith("trimMargin()") == true) schema.trimMargin() else schema.trimIndent()
    }

    private data class RuntimeSchemas(val sources: List<String>, val tools: List<SkillDefinition>)

    private fun runtimeSchemas(): List<RuntimeSchemas> = buildList {
        // 按 InfinityApplication 的登记入口构造真实工具，只替换外部依赖。
        fun cover(vararg files: String, tools: List<SkillDefinition>) {
            val sources = files.map { if ('/' in it) it else "ui/chat/manager/skills/$it" }
            add(RuntimeSchemas(sources, tools))
        }

        val jobs = mockk<BackgroundJobManager>()
        val scripts = mockk<ScriptToolRunner>()
        val exec = mockk<BuiltinExecService> { every { pipAvailable } returns true; every { builtinPtyAvailable } returns true }
        val production = mockk<ProductionRepository>()
        val knowledge = KnowledgeTurnState()
        fun unused(): Nothing = error("Schema 预检无需运行工具")

        cover("RemoteMountSkills.kt", tools = remoteMountTools(mockk(), ::unused) { _, _ -> unused() })
        cover("BuiltinExecSkills.kt", tools = listOf(ShellExecSkill(exec, jobs), PythonExecSkill(exec, jobs)))
        cover("GitExecSkill.kt", tools = listOf(GitExecSkill(exec, jobs)))
        cover("ExecJsSkill.kt", tools = listOf(ExecJsSkill(scripts), RunScriptSkill(scripts)))
        cover("PythonSandboxSkill.kt", tools = listOf(PythonSandboxSkill(scripts)))
        cover("TermuxExecSkill.kt", tools = listOf(TermuxExecSkill({ unused() }, jobs) { true }))
        cover("BackgroundJobSkills.kt", tools = backgroundJobTools(jobs))
        cover("SshSkills.kt", "SftpTransferSkills.kt", tools = sshTools(
            mockk<SshRuntime>(relaxed = true), jobs,
            SftpTransferAccess(workspaceFiles = mockk(), linux = mockk(), linuxAvailable = { true }),
        ))
        cover("SshHostManagementSkills.kt", tools = sshHostManagementTools(mockk(), mockk(), mockk()) { true })
        cover("BrowserSkills.kt", "BrowserDeveloperSkills.kt", tools = browserTools(mockk(), mockk(), mockk()))
        cover("TheaterSkills.kt", tools = theaterTools(mockk()))
        cover("LongTermMemorySkills.kt", tools = longTermMemoryTools(mockk(), mockk()))
        cover("startup/StartupDiagnosticTools.kt", tools = startupDiagnosticTools(mockk()))
        cover("ui/chat/manager/AskUserTool.kt", tools = listOf(AskUserTool()))
        cover("SecretSkills.kt", tools = listOf(RequestSecretSkill(), ShowSecretSkill(mockk())))
        cover("data/branch/SessionBranchTool.kt", tools = listOf(SessionBranchTool()))
        cover("data/branch/SessionCommunicationTools.kt", tools = listOf(SessionListTool { unused() }))
        cover("data/agentconfig/AgentConfigTools.kt", tools = listOf(AgentsReadTool { unused() }, AgentsWriteTool { unused() }))
        cover("AgentTaskSkill.kt", tools = listOf(AgentTaskSkill { unused() }))
        cover("SubagentControlSkills.kt", tools = listOf(AgentWaitSkill { unused() }) +
            listOf("session_read", "session_search", "session_send", "session_stop")
                .map { SessionSubagentSkill(it, emptyList()) })
        cover("StateBoardSkills.kt", tools = listOf(
            StateDefineSkill(mockk()), StateUpdateSkill(mockk()), StateGetSkill(mockk()), StateRemoveSkill(mockk()),
        ))
        cover("ProductionSkills.kt", tools = listOf(
            ProductionDefineSkill(production), ProductionAttachSkill(production), ProductionGetSkill(production),
            ProductionUpdateSkill(production), ProductionRemoveSkill(production), ProductionCutSkill({ unused() }, ::unused),
        ))
        cover("ProductionPrevisSkill.kt", tools = listOf(
            ProductionPrevisSkill({ unused() }, { _, _, _ -> unused() }, ProductionPrevisStore(mockk())),
        ))
        cover("ProductionGenerationSkills.kt", tools = listOf(
            ProductionPlanSkill(::unused), ProductionGenerateSkill(::unused), ProductionGenerationTasksSkill(::unused, ::unused),
        ))
        cover("ProductionProcessingSkills.kt", tools = listOf(
            ProductionOperationsSkill(::unused), ProductionDeriveSkill(::unused), ProductionScoreSkill(::unused),
            ProductionExtendSkill(::unused), ProductionRunSkill(::unused),
        ))
        cover("ComfySkills.kt", tools = comfyTools(repository = mockk(), jobs = jobs))
        cover("KnowledgeSearchSkills.kt", tools = listOf(
            KnowledgeSearchSkill({ unused() }, { unused() }, mockk(), mockk(), null, knowledge),
            RequestKnowledgeAccessSkill(mockk(), { unused() }, { unused() }, knowledge),
        ))
        cover("CopyKnowledgeToLinuxSkill.kt", tools = listOf(
            CopyKnowledgeToLinuxSkill({ unused() }, { unused() }, mockk(), mockk(), mockk(), ::unused) { unused() },
        ))
        cover("PetSkill.kt", tools = listOf(PetSkill(mockk()) { unused() }))
        cover("data/skills/InstallApprovedSkillTool.kt", tools = listOf(InstallApprovedSkillTool(mockk())))
        cover("CalculatorSkill.kt", tools = listOf(CalculatorSkill()))
        cover("WebSearchSkill.kt", tools = listOf(WebSearchSkill(mockk(relaxed = true), mockk(), mockk())))
        cover("WebFetchSkill.kt", tools = listOf(WebFetchSkill(mockk(), networkPolicy = mockk(), tailnetRouting = mockk())))
        cover("ViewMediaSkill.kt", tools = listOf(ViewMediaSkill(mockk()) { unused() }))
        cover("ImageGenerationSkill.kt", tools = listOf(ImageGenerationSkill(providerManager = mockk(), mediaStore = mockk(), providerRequestRouter = mockk())))
        cover("SpeechGenerationSkill.kt", tools = listOf(SpeechGenerationSkill(mockk(), mockk(), ::unused)))
        cover("MusicGenerationSkill.kt", tools = listOf(MusicGenerationSkill(mockk(), mockk(), mockk(), ::unused)))
        cover("MediaFetchSkill.kt", tools = listOf(MediaFetchSkill(mockk(), mockk())))
        cover(
            "MountedWorkspaceSkill.kt", "FileReadSkill.kt", "FileWriteSkill.kt", "FileDiffSkill.kt",
            "FilePatchSkill.kt", "FileListSkill.kt", "FileSearchSkill.kt", "WorkspaceMutationSkills.kt",
            tools = mountedFileTools(),
        )
        cover("InitializePlanSkill.kt", "UpdatePlanSkill.kt", "GetPlanSkill.kt", "DropPlanSkill.kt", tools = listOf(
            InitializePlanSkill(mockk()), UpdatePlanSkill(mockk()), GetPlanSkill(mockk()), DropPlanSkill(mockk()),
        ))
        cover("CanvasSkills.kt", tools = listOf(
            CanvasCreateSkill(mockk()), CanvasUpdateSkill(mockk()), CanvasReadSkill(mockk()), CanvasListSkill(mockk()),
        ))
        cover("ArtifactSkills.kt", tools = listOf(ArtifactPublishSkill(mockk()), ArtifactListSkill(mockk())))
        cover("ReadToolOutputSkill.kt", tools = listOf(ReadToolOutputSkill(mockk())))
        cover("TailnetStatusSkill.kt", tools = listOf(TailnetStatusSkill(mockk())))
        cover("ScheduleSkills.kt", tools = scheduleSkillRegistry(mockk()).getAllSkills())
        cover("AgentSkillTools.kt", tools = AgentSkillToolRegistry(mockk()).getAllSkills())
    }

    private fun mountedFileTools(): List<SkillDefinition> {
        val workspace = mockk<IWorkspaceRepository>()
        val files = mockk<IFileOperationRepository>()
        val mounts = mockk<ExternalWorkspaceAccess>()
        val linux = mockk<LinuxSessionExternalWorkspaceAccess>()
        val builtin = mockk<BuiltinRealPathWorkspaceAccess>()
        val index = FileIndexEventSink.None
        return listOf(
            FileReadSkill(files, workspace), FileWriteSkill(files, workspace), FileDiffSkill(files, workspace),
            FilePatchSkill(files, workspace), FileListSkill(workspace), FileSearchSkill(workspace, files),
            CreateFileSkill(workspace, files), CreateDirectorySkill(workspace), MoveFileSkill(workspace, index),
            DeleteFileSkill(workspace),
        ).map { tool ->
            val mounted = MountedWorkspaceSkill(tool, mounts, workspace, files, index)
            LinuxSessionFileSkill(mounted, { error("Schema 预检无需会话模式") }, linux, workspace, files, index, builtinFiles = builtin)
        }
    }

    private fun assertValid(schemas: List<Pair<String, String>>) {
        val failures = schemas.mapNotNull { (location, schema) ->
            when (val result = validator.validateDefinition(schema)) {
                is ToolSchemaValidation.Valid -> null
                is ToolSchemaValidation.Invalid -> "$location -> ${result.error}"
            }
        }
        assertWithMessage("未通过定义预检的 Schema：\n${failures.joinToString("\n")}")
            .that(failures).isEmpty()
    }
}

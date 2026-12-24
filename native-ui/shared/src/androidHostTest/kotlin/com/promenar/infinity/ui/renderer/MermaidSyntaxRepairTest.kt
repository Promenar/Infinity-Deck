package com.promenar.infinity.ui.renderer

import org.junit.Assert.assertEquals
import org.junit.Test

class MermaidSyntaxRepairTest {
    @Test
    fun repairsRealRecordingBareQuotedTargetsAfterEdgeLabels() {
        val raw = """
            flowchart TD
                A["技术与工具选型"] --> B["PI / MIIMX 工具"]
                A --> C["小米设备部署"]
                A --> D["智能体分装技术"]
                B -->|"评估结论"|"工具调用能力太弱<br>仅为纯音频、适合单一功能<br>不建议使用 MINIMIX"
                C -->|"成本评估"|"成本不高<br>考虑按需部署"
                D -->|"技术路线"|"DSH / DI 串等<br>技术很牛但非首选习惯"
        """.trimIndent()

        val expected = """
            flowchart TD
                A["技术与工具选型"] --> B["PI / MIIMX 工具"]
                A --> C["小米设备部署"]
                A --> D["智能体分装技术"]
                B -->|"评估结论"| auto_node_1["工具调用能力太弱<br>仅为纯音频、适合单一功能<br>不建议使用 MINIMIX"]
                C -->|"成本评估"| auto_node_2["成本不高<br>考虑按需部署"]
                D -->|"技术路线"| auto_node_3["DSH / DI 串等<br>技术很牛但非首选习惯"]
        """.trimIndent()

        assertEquals(expected, repairMermaidSyntax(raw))
    }

    @Test
    fun repairsBareQuotedSourcesTargetsAndChainsWithoutIdCollision() {
        val raw = """
            flowchart LR
                auto_node_1["已有节点"] --> "下一步" --> "终点"
                "起点文字" -.->|"分支"| auto_node_1
        """.trimIndent()

        val expected = """
            flowchart LR
                auto_node_1["已有节点"] --> auto_node_2["下一步"] --> auto_node_3["终点"]
                auto_node_4["起点文字"] -.->|"分支"| auto_node_1
        """.trimIndent()

        assertEquals(expected, repairMermaidSyntax(raw))
    }

    @Test
    fun wrapsUnquotedParenthesesInSimpleBracketNodesWhileKeepingSpecialShapes() {
        val raw = """
            graph TD
                A[产品方案 (Beta)] --> B[(数据库)]
                B --> C[[子流程]]
                C --> D[/输入数据/]
                D --> E["已加引号 (保留)"]
        """.trimIndent()

        val expected = """
            graph TD
                A["产品方案 (Beta)"] --> B[(数据库)]
                B --> C[[子流程]]
                C --> D[/输入数据/]
                D --> E["已加引号 (保留)"]
        """.trimIndent()

        assertEquals(expected, repairMermaidSyntax(raw))
    }

    @Test
    fun leavesValidSequenceAndFlowchartDiagramsUntouched() {
        val sequence = """
            sequenceDiagram
                participant U as 原始用户 (1-2台电脑)
                participant S as 系统测试环节
                U->>S: 并发突增至 20、30、40 且无频控
        """.trimIndent()

        val validFlow = """
            flowchart LR
                A["虚空创造需求"] -->|"Fv开发论坛"| B["产品卖不掉还要养人 (失败)"]
                C["内部激发需求"] -->|"强势超级个体推动"| D["协助创业老师 / 行业大咖"]
        """.trimIndent()

        assertEquals(sequence, repairMermaidSyntax(sequence))
        assertEquals(validFlow, repairMermaidSyntax(validFlow))
    }
}

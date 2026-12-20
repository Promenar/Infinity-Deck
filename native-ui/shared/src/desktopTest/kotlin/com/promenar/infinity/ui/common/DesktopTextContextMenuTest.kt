package com.promenar.infinity.ui.common

import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.chat.quote.QuoteMenuItemKey
import org.junit.jupiter.api.Test

@OptIn(ExperimentalFoundationApi::class)
class DesktopTextContextMenuTest {
    private val zhLabels = DesktopStandardContextLabels(
        cut = "剪切",
        copy = "复制",
        paste = "粘贴",
        selectAll = "全选",
    )

    private fun rawItem(
        key: Any,
        label: String,
        enabled: Boolean = true,
    ) = DesktopRawContextMenuItem(
        key = key,
        label = label,
        enabled = enabled,
        onClick = {},
    )

    @Test
    fun `开启新上下文菜单管线开关使桌面端文本区进入主题化路径`() {
        enableDesktopNewTextContextMenu()
        assertThat(ComposeFoundationFlags.isNewContextMenuEnabled).isTrue()
    }

    @Test
    fun `助手正文划词有选区时首位展示引用并按分组衔接整条消息操作与删除`() {
        val items = listOf(
            rawItem(TextContextMenuKeys.CopyKey, "Copy", enabled = true),
            rawItem(TextContextMenuKeys.SelectAllKey, "Select All", enabled = true),
            rawItem(QuoteMenuItemKey, "引用", enabled = true),
            rawItem(DesktopContextMenuActionKey.QuoteFullMessage, "引用回复"),
            rawItem(DesktopContextMenuActionKey.CopyFullText, "复制全文"),
            rawItem(DesktopContextMenuActionKey.ReadAloud(active = false), "朗读"),
            rawItem(DesktopContextMenuActionKey.Regenerate, "重新生成"),
            rawItem(DesktopContextMenuActionKey.Branch, "从此消息创建分支"),
            rawItem(DesktopContextMenuActionKey.CopyAllProcess, "复制全部过程"),
            rawItem(DesktopContextMenuActionKey.Delete, "删除"),
        )

        val entries = resolveDesktopTextContextMenuEntries(
            rawItems = items,
            standardLabels = zhLabels,
            isMacOs = true,
            onInvoke = {},
        )

        val labels = entries.map { entry ->
            when (entry) {
                ResolvedDesktopContextEntry.Divider -> "---"
                is ResolvedDesktopContextEntry.Action -> entry.label
            }
        }
        assertThat(labels).containsExactly(
            "引用",
            "复制",
            "全选",
            "---",
            "复制全文",
            "朗读",
            "重新生成",
            "从此消息创建分支",
            "复制全部过程",
            "---",
            "删除",
        ).inOrder()

        val quote = entries[0] as ResolvedDesktopContextEntry.Action
        val copy = entries[1] as ResolvedDesktopContextEntry.Action
        val selectAll = entries[2] as ResolvedDesktopContextEntry.Action
        val delete = entries.last() as ResolvedDesktopContextEntry.Action
        assertThat(quote.accentIcon).isTrue()
        assertThat(copy.shortcut).isEqualTo("⌘C")
        assertThat(selectAll.shortcut).isEqualTo("⌘A")
        assertThat(delete.destructive).isTrue()
    }

    @Test
    fun `助手正文无选区直接右键隐藏选区复制并以引用回复与复制全文领衔`() {
        val items = listOf(
            rawItem(TextContextMenuKeys.CopyKey, "Copy", enabled = false),
            rawItem(TextContextMenuKeys.SelectAllKey, "Select All", enabled = true),
            rawItem(QuoteMenuItemKey, "引用", enabled = true),
            rawItem(DesktopContextMenuActionKey.QuoteFullMessage, "引用回复"),
            rawItem(DesktopContextMenuActionKey.CopyFullText, "复制全文"),
            rawItem(DesktopContextMenuActionKey.ReadAloud(active = true), "停止朗读"),
            rawItem(DesktopContextMenuActionKey.Regenerate, "重新生成"),
            rawItem(DesktopContextMenuActionKey.Delete, "删除"),
        )

        val entries = resolveDesktopTextContextMenuEntries(
            rawItems = items,
            standardLabels = zhLabels,
            isMacOs = true,
            onInvoke = {},
        )

        val labels = entries.map { entry ->
            when (entry) {
                ResolvedDesktopContextEntry.Divider -> "---"
                is ResolvedDesktopContextEntry.Action -> entry.label
            }
        }
        assertThat(labels).containsExactly(
            "引用回复",
            "复制全文",
            "全选",
            "---",
            "停止朗读",
            "重新生成",
            "---",
            "删除",
        ).inOrder()

        val readAloud = entries[4] as ResolvedDesktopContextEntry.Action
        assertThat(readAloud.accentIcon).isTrue()
    }

    @Test
    fun `输入框右键菜单保留禁用状态并按平台映射快捷键`() {
        val items = listOf(
            rawItem(TextContextMenuKeys.PasteKey, "Paste", enabled = true),
            rawItem(TextContextMenuKeys.CutKey, "Cut", enabled = false),
            rawItem(TextContextMenuKeys.CopyKey, "Copy", enabled = false),
            rawItem(TextContextMenuKeys.SelectAllKey, "Select All", enabled = true),
        )

        val macEntries = resolveDesktopTextContextMenuEntries(
            rawItems = items,
            standardLabels = zhLabels,
            isMacOs = true,
            onInvoke = {},
        )
        assertThat(macEntries.map { if (it is ResolvedDesktopContextEntry.Action) "${it.label}:${it.shortcut}:${it.enabled}" else "---" })
            .containsExactly(
                "剪切:⌘X:false",
                "复制:⌘C:false",
                "粘贴:⌘V:true",
                "---",
                "全选:⌘A:true",
            )
            .inOrder()

        val linuxEntries = resolveDesktopTextContextMenuEntries(
            rawItems = items,
            standardLabels = zhLabels,
            isMacOs = false,
            onInvoke = {},
        )
        val paste = linuxEntries[2] as ResolvedDesktopContextEntry.Action
        assertThat(paste.shortcut).isEqualTo("Ctrl+V")
    }

    @Test
    fun `剧场消息附加书签等扩展动作归入主操作组并位于删除之前`() {
        val items = listOf(
            rawItem(TextContextMenuKeys.SelectAllKey, "Select All", enabled = true),
            rawItem(DesktopContextMenuActionKey.CopyFullText, "复制全文"),
            rawItem(DesktopContextMenuActionKey.Edit, "编辑"),
            rawItem(DesktopContextMenuActionKey.Extra("theater_bookmark", Icons.Rounded.BookmarkAdd, false), "加入书签"),
            rawItem(DesktopContextMenuActionKey.Delete, "删除"),
        )

        val entries = resolveDesktopTextContextMenuEntries(
            rawItems = items,
            standardLabels = zhLabels,
            isMacOs = true,
            onInvoke = {},
        )
        val labels = entries.map { if (it is ResolvedDesktopContextEntry.Action) it.label else "---" }
        assertThat(labels).containsExactly(
            "复制全文",
            "全选",
            "---",
            "编辑",
            "加入书签",
            "---",
            "删除",
        ).inOrder()
    }

    @Test
    fun `输入框挂载覆盖粘贴后顶替内置PasteKey且不产生双粘贴项并允许图片剪贴板启用`() {
        var overrideInvoked = false
        var builtInInvoked = false
        val items = listOf(
            DesktopRawContextMenuItem(TextContextMenuKeys.CutKey, "Cut", enabled = false, onClick = {}),
            DesktopRawContextMenuItem(TextContextMenuKeys.CopyKey, "Copy", enabled = false, onClick = {}),
            DesktopRawContextMenuItem(TextContextMenuKeys.PasteKey, "Paste", enabled = false, onClick = { builtInInvoked = true }),
            DesktopRawContextMenuItem(
                DesktopContextMenuActionKey.OverridePaste(allowImages = true),
                "粘贴",
                enabled = true,
                onClick = { overrideInvoked = true },
            ),
            DesktopRawContextMenuItem(TextContextMenuKeys.SelectAllKey, "Select All", enabled = true, onClick = {}),
        )

        val entries = resolveDesktopTextContextMenuEntries(
            rawItems = items,
            standardLabels = zhLabels,
            isMacOs = true,
            onInvoke = { item -> item.onClick(object : androidx.compose.foundation.text.contextmenu.data.TextContextMenuSession { override fun close() {} }) },
        )

        val summary = entries.map { entry ->
            when (entry) {
                ResolvedDesktopContextEntry.Divider -> "---"
                is ResolvedDesktopContextEntry.Action -> "${entry.label}:${entry.shortcut}:${entry.enabled}"
            }
        }
        assertThat(summary).containsExactly(
            "剪切:⌘X:false",
            "复制:⌘C:false",
            "粘贴:⌘V:true",
            "---",
            "全选:⌘A:true",
        ).inOrder()

        val pasteEntry = entries[2] as ResolvedDesktopContextEntry.Action
        pasteEntry.onClick()
        assertThat(overrideInvoked).isTrue()
        assertThat(builtInInvoked).isFalse()
    }
}

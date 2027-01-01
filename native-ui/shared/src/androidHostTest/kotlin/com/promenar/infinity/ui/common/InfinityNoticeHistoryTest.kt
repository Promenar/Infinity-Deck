package com.promenar.infinity.ui.common

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.InfinityNoticeSeverity.ERROR
import com.promenar.infinity.ui.common.InfinityNoticeSeverity.INFO
import com.promenar.infinity.ui.common.InfinityNoticeSeverity.SUCCESS
import com.promenar.infinity.ui.common.InfinityNoticeSource.MEDIA
import com.promenar.infinity.ui.common.InfinityNoticeSource.SYNC
import org.junit.Test

class InfinityNoticeHistoryTest {
    private var now = 0L
    private val history = InfinityNoticeHistory { now }
    private val host = InfinityNoticeController(history)

    @Test
    fun `只有业务发布写入历史 同源同级同事件同文一分钟内合并并重新未读`() {
        host.show(INFO, " ")
        assertThat(history.rows).isEmpty()
        host.show(ERROR, "下载失败", source = MEDIA, eventId = "1")
        val first = history.rows.single()
        host.dismiss()
        history.read(first.id)
        assertThat(history.unread).isEqualTo(0)
        now += 60_000
        InfinityNoticeController(history).show(ERROR, " 下载失败 ", source = MEDIA, eventId = "1")
        assertThat(history.rows.single()).isEqualTo(first.copy(count = 2, at = now))
        assertThat(history.unread).isEqualTo(1)
        host.show(INFO, "下载失败", source = MEDIA, eventId = "1")
        host.show(ERROR, "下载失败", source = SYNC, eventId = "1")
        host.show(ERROR, "下载失败", source = MEDIA, eventId = "2")
        host.show(ERROR, "连接失败", source = MEDIA, eventId = "1")
        now += 60_001
        host.show(ERROR, "下载失败", source = MEDIA, eventId = "1")
        assertThat(history.rows).hasSize(6)
        assertThat(history.unread).isEqualTo(5)
        history.recover(MEDIA, "1")
        assertThat(history.rows.count { it.recovered && it.read }).isEqualTo(3)
        assertThat(history.unread).isEqualTo(2)
        host.show(ERROR, "下载失败", source = MEDIA, eventId = "1")
        assertThat(history.rows.first().count).isEqualTo(1)
        history.delete(history.rows.first().id)
        assertThat(history.unread).isEqualTo(2)
        history.readAll()
        assertThat(history.unread).isEqualTo(0)
        history.clear()
        assertThat(history.rows).isEmpty()
    }

    @Test
    fun `受限来源及任意动态正文不会进入历史 行内操作只在当前胶囊有效`() {
        var actions = 0
        val action = InfinityNoticeAction("临时操作") { actions++ }
        host.show(ERROR, "保密操作 私人正文", "私人副标题", action, source = MEDIA, eventId = "敏感业务标识")
        host.show(INFO, "未知来源 私人正文")
        host.show(ERROR, "私人正文", source = MEDIA)
        host.show(SUCCESS, "已复制", source = InfinityNoticeSource.KEYCHAIN)
        assertThat(actions).isEqualTo(0)
        val log = history.rows.toString()
        listOf("私人", "临时操作", "敏感业务标识", "已复制").forEach { assertThat(log).doesNotContain(it) }
        assertThat(history.rows.last().text).isEqualTo("保密操作通知")
        host.show(SUCCESS, "图片已保存", action = action, source = MEDIA)
        assertThat(history.rows.first().text).isEqualTo("图片已保存")
        host.current?.action?.onClick?.invoke()
        assertThat(actions).isEqualTo(1)
        assertThat(history.rows.first().important).isFalse()
    }

    @Test
    fun `历史最多五百条 七天边界清退且普通通知不计角标`() {
        repeat(501) {
            host.show(INFO, "已复制", source = MEDIA, eventId = it.toString())
            now++
        }
        assertThat(history.rows).hasSize(500)
        assertThat(history.rows.last().at).isEqualTo(1L)
        assertThat(history.unread).isEqualTo(0)
        now = 7L * 86_400_000L + 499
        history.prune()
        assertThat(history.rows.single().at).isEqualTo(500L)
        now++
        host.show(INFO, "已保存", source = MEDIA)
        assertThat(history.rows.single().at).isEqualTo(now)
    }

    @Test
    fun `替换或退场中的旧操作无法触发 当前操作只执行一次且不吞下一条`() {
        var actions = 0
        val action = InfinityNoticeAction("撤销") {
            actions++
            host.show(SUCCESS, "已撤销", source = MEDIA)
        }
        val previous = host.show(INFO, "已删除", action = action, source = MEDIA)
        val current = host.show(INFO, "已删除", action = action, source = MEDIA)
        host.performAction(previous)
        assertThat(actions).isEqualTo(0)
        host.performAction(current)
        host.performAction(current)
        assertThat(actions).isEqualTo(1)
        assertThat(host.current?.message).isEqualTo("已撤销")
        assertThat(history.rows).hasSize(2)
    }

    @Test
    fun `动态文件路径和操作参数只保留安全摘要`() {
        host.show(SUCCESS, "已保存到 /私人目录/文档", source = MEDIA)
        host.show(SUCCESS, "已保存到 /另一目录/文档", source = MEDIA)
        assertThat(history.rows.map { it.text }).containsExactly("已保存", "已保存")
        host.show(INFO, "已删除 3 条消息", source = InfinityNoticeSource.CHAT)
        assertThat(history.rows.first().text).isEqualTo("已删除 3 条消息")
    }
}

package com.promenar.infinity.data.production

import com.promenar.infinity.domain.mediagen.MediaTask

interface ReviewMessageStrings {
    fun text(key: String, vararg args: Any): String
}

object ProductionReviewMessage {
    const val MAX_OPEN_ITEMS = 12
    fun compose(production: Production, tasks: List<MediaTask>, strings: ReviewMessageStrings): String? {
        val entries = production.unsentReviews()
        if (entries.isEmpty()) return null
        val stats = productionCostStats(production, tasks)
        val openItems = productionOpenItems(production, tasks, stats)
        return buildString {
            appendLine(strings.text("intro"))
            appendLine(strings.text("title", production.nextReviewRound))
            listOf(ReviewKind.APPROVE to "approve", ReviewKind.REJECT to "reject", ReviewKind.SUGGEST to "suggest").forEach { (kind, key) ->
                val group = entries.filter { it.kind == kind }
                if (group.isNotEmpty()) {
                    appendLine()
                    appendLine(strings.text(key))
                    group.forEach { entry ->
                        append("- ").append(reviewTargetLabel(production, entry.target, strings))
                        entry.note?.trim()?.takeIf { it.isNotEmpty() }?.let { append(": ").append(it) }
                        appendLine()
                    }
                }
            }
            if (openItems.isNotEmpty()) {
                appendLine()
                appendLine(strings.text("open"))
                openItems.take(MAX_OPEN_ITEMS).forEach { item ->
                    fun label(target: ReviewTarget?) = target?.let { reviewTargetLabel(production, it, strings) }.orEmpty()
                    val text = when (item) {
                        is OpenItem.Run, is OpenItem.Chain, is OpenItem.UnregisteredFile -> productionProgressItemText(item).orEmpty().take(300)
                        is OpenItem.FailedTask -> strings.text("failed", item.taskId, label(item.target), item.error.orEmpty())
                        is OpenItem.CanceledTask -> strings.text("canceled", item.taskId, label(item.target))
                        is OpenItem.Rejected -> strings.text("rejected", label(item.target))
                        is OpenItem.CostAlert -> strings.text("cost", label(item.target), item.count.total)
                    }
                    appendLine("- ${text.take(300)}")
                }
                if (openItems.size > MAX_OPEN_ITEMS) appendLine(strings.text("overflow", openItems.size))
            }
        }.trimEnd()
    }
}

internal fun reviewTargetLabel(p: Production, target: ReviewTarget, strings: ReviewMessageStrings): String {
    val episode = p.reviewEpisode(target.episodeId)
    val episodeName = strings.text("episode", episode?.number ?: target.episodeId.orEmpty(), episode?.title.orEmpty())
    val shot = p.reviewShot(target)
    fun shotName() = strings.text("shot", episodeName, target.shotCode.orEmpty(), shot?.title.orEmpty())
    return when (target.kind) {
        ReviewTargetKind.PROJECT -> strings.text("project", p.title)
        ReviewTargetKind.EPISODE -> episodeName
        ReviewTargetKind.SHOT -> shotName()
        ReviewTargetKind.TAKE -> strings.text("take", shotName(), shot?.takes?.indexOfFirst { it.id == target.takeId }?.takeIf { it >= 0 }?.plus(1) ?: target.takeId.orEmpty())
        ReviewTargetKind.ASSET_VERSION -> strings.text("asset", p.assets.firstOrNull { it.id == target.assetId }?.name ?: target.assetId.orEmpty(), target.version ?: "?")
        ReviewTargetKind.ASSET_LOOK -> {
            val asset = p.assets.firstOrNull { it.id == target.assetId }
            val lookName = asset?.looks?.firstOrNull { it.id == target.lookId }?.name ?: target.lookId.orEmpty()
            strings.text("asset_look", asset?.name ?: target.assetId.orEmpty(), lookName)
        }
        ReviewTargetKind.ASSET_VIEWS -> strings.text("asset_views", p.assets.firstOrNull { it.id == target.assetId }?.name ?: target.assetId.orEmpty())
        ReviewTargetKind.SCRIPT -> strings.text("script", episodeName)
        ReviewTargetKind.SCENE -> strings.text("scene", episodeName, target.sceneCode.orEmpty(), episode?.scenes?.firstOrNull { it.code == target.sceneCode }?.heading.orEmpty())
        ReviewTargetKind.CUT -> {
            val cut = p.cuts.firstOrNull { it.id == target.cutId }
            val ep = p.reviewEpisode(cut?.episodeId)
            strings.text("cut", ep?.title ?: cut?.episodeId.orEmpty(), cut?.number ?: target.cutId.orEmpty())
        }
        ReviewTargetKind.CHANGE_REQUEST -> {
            val request = p.changeRequests.firstOrNull { it.id == target.requestId }
            val label = request?.let { reviewTargetLabel(p, ReviewTarget.shot(it.episodeId, it.shotCode), strings) } ?: target.requestId.orEmpty()
            strings.text("change", label, request?.changes?.keys?.joinToString(", ") { strings.text("field_$it") }.orEmpty())
        }
    }
}

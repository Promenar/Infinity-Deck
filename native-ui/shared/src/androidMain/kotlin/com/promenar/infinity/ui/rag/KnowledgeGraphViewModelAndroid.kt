package com.promenar.infinity.ui.rag

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.rag.GraphStore
import com.promenar.infinity.data.rag.KgCollectionSummary
import com.promenar.infinity.data.repository.KnowledgeGraphRepository
import com.promenar.infinity.domain.repository.IKnowledgeGraphRepository
import com.promenar.infinity.platform.LegacyApplication

/** Android 兼容构造入口：保留旧签名供单测与 Android 调用方直接传入 [Application]。 */
fun KnowledgeGraphViewModel(
    repo: IKnowledgeGraphRepository,
    graphStore: GraphStore,
    application: Application,
    timelineSource: KgGraphTimelineSource? = null,
    collectionLoader: (suspend () -> List<KgCollectionSummary>)? = null,
): KnowledgeGraphViewModel = KnowledgeGraphViewModel(
    repo = repo,
    graphStore = graphStore,
    timelineSource = timelineSource,
    collectionLoader = collectionLoader,
    database = if (collectionLoader == null) (application as InfinityApplication).database else null,
)

/** Android 兼容工厂：从 [InfinityApplication] 装配知识图谱仓储与数据库。 */
internal actual fun legacyKnowledgeGraphViewModelFactory(
    application: LegacyApplication,
): ViewModelProvider.Factory {
    val app = application as InfinityApplication
    val repo = KnowledgeGraphRepository(
        kgNodeDao = app.database.kgNodeDao(),
        kgEdgeDao = app.database.kgEdgeDao(),
    )
    return KnowledgeGraphViewModel.factory(
        repo = repo,
        graphStore = app.graphStore,
        database = app.database,
    )
}

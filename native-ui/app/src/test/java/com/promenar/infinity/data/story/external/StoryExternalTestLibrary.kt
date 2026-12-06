package com.promenar.infinity.data.story.external

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.KgEdgeEntity
import com.promenar.infinity.data.local.db.entity.KgEvidenceEntity
import com.promenar.infinity.data.local.db.entity.KgNodeEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.rag.documentVectorMetadata
import com.promenar.infinity.data.rag.withVectorSpaceMetadata
import com.promenar.infinity.data.repository.CompositeWorkspaceConstants
import com.promenar.infinity.data.story.retrieval.toStoryBlob

internal class StoryExternalTestLibrary(private val db: InfinityDatabase) {
    val work = "work:novel"
    val folder = "novel"
    val first = "part-1"
    val future = "part-2"

    suspend fun seed() = db.withTransaction {
        db.sessionDao().insert(SessionEntity(CompositeWorkspaceConstants.GLOBAL_KNOWLEDGE_SESSION_ID,
            "__system__", "资料库", workspaceRootUuid = "library", createdAt = 1, updatedAt = 1))
        db.fileEntryDao().insertAllAbort(listOf(file("library", directory = true, parent = null),
            file(folder, directory = true), file(first, "第1章.md", parent = folder),
            file(future, "第2章.md", parent = folder)))
        val sql = db.openHelper.writableDatabase
        sql.execSQL("INSERT INTO kg_collections(id,kind,title,created_at) VALUES(?,'work','小说',1)", arrayOf(work))
        sql.execSQL("INSERT INTO kg_collections(id,kind,title,created_at) VALUES('shared','shared','共享库',1)")
        sql.execSQL("INSERT INTO kg_collections(id,kind,title,created_at) VALUES('session:forged','work','密室',1)")
        sql.execSQL("INSERT INTO kg_collection_members(doc_id,collection_id) VALUES(?,?),(?,?)",
            arrayOf(first, work, future, work))
    }

    fun file(
        id: String, title: String = "$id.md", directory: Boolean = false, parent: String? = "library",
    ) = FileEntry(id, "library", parent, title, "hash-$id", mimeType = if (directory) null else "text/markdown",
        isDirectory = directory, physicalRootPath = "library-fixture", materializedPath = "/$id", createdAt = 1, updatedAt = 1)

    suspend fun chunk(
        id: String, text: String, key: String? = null, embedding: FloatArray = floatArrayOf(1f, 0f),
        session: String? = null, documentId: String = id, chunkId: String = "chunk-$id",
    ) {
        db.vectorDao().insert(VectorEntity(chunkId, docId = documentId, fileUuid = id, sessionId = session,
            content = text, embedding = embedding.toStoryBlob(),
            metadata = withVectorSpaceMetadata(documentVectorMetadata(id, 0, "$id.md"), key), createdAt = 1))
    }

    suspend fun relation(
        docId: String, target: String, collection: String = work, suffix: String = docId,
        sourceType: String = "document", task: String = suffix,
    ) {
        val anchor = "$collection-anchor"
        val node = "$collection-$suffix-target"
        val edge = "$collection-$suffix-edge"
        db.kgNodeDao().insert(KgNodeEntity(anchor, "anchor", "person", createdAt = 1, collectionId = collection))
        db.kgNodeDao().insert(KgNodeEntity(node, target, "person", createdAt = 1, collectionId = collection))
        db.kgEdgeDao().insert(KgEdgeEntity(edge, anchor, node, "相遇", createdAt = 1, collectionId = collection))
        for ((index, id) in listOf(anchor, node, null).withIndex()) {
            db.kgEvidenceDao().insert(KgEvidenceEntity("$edge-$index", nodeId = id, edgeId = edge.takeIf { id == null },
                sourceType = sourceType, docId = docId, contentHash = "hash-$docId", taskId = task, createdAt = 1,
                workspaceDocument = true, weight = if (id == null) 1.0 else null))
        }
    }
}

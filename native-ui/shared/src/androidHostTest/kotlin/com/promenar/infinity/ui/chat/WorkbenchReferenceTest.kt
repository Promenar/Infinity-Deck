package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.git.*
import com.promenar.infinity.domain.files.*
import com.promenar.infinity.ui.chat.components.ResourceExplorerWorkspaceMode
import com.promenar.infinity.ui.git.workspaceTotals
import org.junit.jupiter.api.Test

class WorkbenchReferenceTest {
    @Test fun referenceOnlyUsesLastTokenAndKeepsDraft() {
        assertThat(referenceQuery("比较 @src/ui")).isEqualTo("src/ui")
        assertThat(referenceQuery("@")).isEmpty()
        assertThat(referenceQuery("比较 @src/ui ")).isNull()
        assertThat(referenceQuery("abc@example.net")).isNull()
        assertThat(referenceQuery("@../outside")).isNull()
        assertThat(referenceQuery("@/etc")).isNull()
        assertThat(referenceQuery("@x/../a")).isNull()
        assertThat(insertReference("比较 @src", "src/two names.kt")).isEqualTo("比较 @\"src/two names.kt\" ")
        assertThat(insertReference("新的输入", "src/a")).isEqualTo("新的输入")
        assertThat(insertReference("比较 @", "a\nb")).isEqualTo("比较 @")
    }

    @Test fun locationIsBoundToSessionAndWorkspace() {
        val project = FileLocation("desktop-workspace:hash", FileLocationKind.PROJECT, "文件",
            FileLocationCapabilities(false,false,false), sessionId = "s", workspaceId = "id")
        val mode = ResourceExplorerWorkspaceMode.Directory("id", "文件", "local")
        assertThat(repositoryLocationId("s",mode,listOf(project))).isEqualTo(project.id)
        assertThat(repositoryLocationId("other",mode,listOf(project))).isNull()
        assertThat(repositoryLocationId("s",mode,listOf(project.copy(accessLost=true)))).isNull()
        assertThat(repositoryLocationId("s",mode,listOf(project.copy(workspaceId="other")))).isNull()
        assertThat(repositoryLocationId("s",mode,listOf(project.copy(isSecondarySessionPrivate=true)))).isNull()
        assertThat(repositoryFileRef("id", "a/../b")).isNull()
        assertThat(repositoryFileRef("id", "a\\b")).isNull()
    }

    @Test fun directoriesHiddenItemsAndAmbiguousLines() {
        val file = FileItem(FileRef("id","/src/test.kt"),"test.kt",false,0L,0L)
        val other = file.copy(ref=FileRef("id","/ui/test.kt"))
        val hits = rankReferences(listOf(file,other,file,file.copy(ref=FileRef("id","/.git/test.kt"))),"id","test")
        assertThat(hits.map { it.ref.path }).containsExactly("/src/test.kt","/ui/test.kt")
        assertThat(rankReferences(hits,"id","ui/test")).containsExactly(other)
        assertThat(rankReferences(hits,"other","test")).isEmpty()
        assertThat(sourceLineValid(FilePreview.Text("a\nb",true,false),2)).isFalse()
        assertThat(sourceLineValid(FilePreview.Text("a\nb",false,false),2)).isTrue()
        assertThat(sourceLineValid(FilePreview.Text("a\nb",false,false),3)).isFalse()
    }

    @Test fun gitHonorsUnknownDuplicateAndTruncatedCounts() {
        val a = GitFileChange("a", GitChangeKind.MODIFIED,addedLines=5,removedLines=3)
        val staged = GitChangeList(listOf(a))
        val status = GitStatus("main",false,"abcd",false,staged, GitChangeList.Empty, GitChangeList.Empty)
        assertThat(workspaceTotals(status).added).isEqualTo(5L)
        assertThat(workspaceTotals(status).removed).isEqualTo(3L)
        val both = workspaceTotals(status.copy(unstaged=staged))
        assertThat(both.count).isEqualTo(1)
        assertThat(both.added).isNull()
        assertThat(workspaceTotals(status.copy(staged=staged.copy(truncated=true))).added).isNull()
        assertThat(workspaceTotals(status.copy(staged=GitChangeList(listOf(a.copy(removedLines=null))))).added).isNull()
    }
}

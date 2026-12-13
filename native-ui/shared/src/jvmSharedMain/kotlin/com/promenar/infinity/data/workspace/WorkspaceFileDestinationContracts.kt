package com.promenar.infinity.data.workspace

import com.promenar.infinity.domain.storage.ExternalFolderPaths
import kotlinx.serialization.Serializable

/** 默认文件落点只表达存储归属，运行模式负责呈现路径。 */
@Serializable
enum class WorkspaceDefaultFileDestination { SESSION_PRIVATE, PRIMARY_WORKSPACE }

/** 画布镜像固定首次写出的登记工作区；私有根始终归属当前会话。 */
@Serializable
data class WorkspaceFileDestinationBinding(
    val destination: WorkspaceDefaultFileDestination,
    val workspaceId: String? = null,
)

/** 路径呈现与私有入口解析必须配对替换，Linux 可将私有目标呈现为 `/home/session`。 */
fun interface WorkspaceFilePathPresenter {
    fun present(destination: WorkspaceDefaultFileDestination, relativePath: String, privatePrimary: Boolean): String

    fun privateRelativePath(path: String): String? = SessionPrivateWorkspacePaths.relative(path)
}

object BuiltinWorkspaceFilePathPresenter : WorkspaceFilePathPresenter {
    override fun present(destination: WorkspaceDefaultFileDestination, relativePath: String, privatePrimary: Boolean): String {
        val relative = ExternalFolderPaths.normalize(relativePath)
        return if (destination == WorkspaceDefaultFileDestination.SESSION_PRIVATE && !privatePrimary) {
            SessionPrivateWorkspacePaths.virtual(relative)
        } else relative
    }
}

package com.promenar.infinity.navigation

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** 宽屏剧场右列可直接承载的详情目标。 */
internal sealed interface TheaterPaneTarget {
    data class Room(val sessionId: String) : TheaterPaneTarget
    data object CreateRoom : TheaterPaneTarget
    data object CreateNovelRoom : TheaterPaneTarget
    data class EditCharacter(val cardId: String?) : TheaterPaneTarget
    data class EditLorebook(val bookId: String?) : TheaterPaneTarget
    data class EditScene(val sceneId: String?) : TheaterPaneTarget
}

private val TheaterRoomRouteBase = NavDestinations.THEATER_ROOM.substringBefore('/')
private val TheaterCreateRoomRouteBase = NavDestinations.THEATER_CREATE_ROOM
private val TheaterCreateNovelRoomRouteBase = NavDestinations.THEATER_CREATE_NOVEL_ROOM
private val TheaterCharacterEditRouteBase = NavDestinations.THEATER_CHARACTER_EDIT.substringBefore('?')
private val TheaterLorebookEditRouteBase = NavDestinations.THEATER_LOREBOOK_EDIT.substringBefore('?')
private val TheaterSceneEditRouteBase = NavDestinations.THEATER_SCENE_EDIT.substringBefore('?')

private val TheaterReclaimableRouteBases = setOf(
    TheaterRoomRouteBase,
    TheaterCreateRoomRouteBase,
    TheaterCreateNovelRoomRouteBase,
    TheaterCharacterEditRouteBase,
    TheaterLorebookEditRouteBase,
    TheaterSceneEditRouteBase,
)

internal fun isTheaterPaneRoute(route: String): Boolean =
    route.substringBefore('?').substringBefore('/') in TheaterReclaimableRouteBases

internal fun parseTheaterPaneTarget(route: String?): TheaterPaneTarget? {
    if (route.isNullOrBlank()) return null
    val path = route.substringBefore('?')
    val query = route.substringAfter('?', "")
    return when {
        path.startsWith("$TheaterRoomRouteBase/") -> {
            val encodedId = path.removePrefix("$TheaterRoomRouteBase/")
            val sessionId = decodeRouteSegment(encodedId)
            sessionId.takeIf(String::isNotBlank)?.let(TheaterPaneTarget::Room)
        }
        path == TheaterCreateRoomRouteBase -> TheaterPaneTarget.CreateRoom
        path == TheaterCreateNovelRoomRouteBase -> TheaterPaneTarget.CreateNovelRoom
        path == TheaterCharacterEditRouteBase -> {
            TheaterPaneTarget.EditCharacter(extractQueryParam(query, "cardId"))
        }
        path == TheaterLorebookEditRouteBase -> {
            TheaterPaneTarget.EditLorebook(extractQueryParam(query, "bookId"))
        }
        path == TheaterSceneEditRouteBase -> {
            TheaterPaneTarget.EditScene(extractQueryParam(query, "sceneId"))
        }
        else -> null
    }
}

private fun extractQueryParam(query: String, key: String): String? {
    if (query.isBlank()) return null
    val raw = query.split('&')
        .firstOrNull { it.substringBefore('=') == key }
        ?.substringAfter('=', "")
        ?.takeIf(String::isNotBlank)
        ?: return null
    return decodeRouteSegment(raw).takeIf(String::isNotBlank)
}

private fun decodeRouteSegment(value: String): String =
    runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

/**
 * 窗口变宽时收回主标签页之上的剧场整页路由（房间、新建房间、角色编辑、世界书编辑），
 * 返回栈顶路由供双栏右列接管；若包含非剧场页面则原样压回并返回 null。
 */
internal fun SettingsBackStack.takeTheaterPageAboveMainTabs(): String? =
    takePagesAboveMainTabs(::isTheaterPaneRoute) { routes ->
        routes.lastOrNull()?.takeIf { parseTheaterPaneTarget(it) != null }?.let(::listOf)
    }?.singleOrNull()

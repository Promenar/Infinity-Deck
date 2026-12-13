package com.promenar.infinity.ui.rag.canvas

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_type_concept
import com.promenar.infinity.resources.kg_type_document
import com.promenar.infinity.resources.kg_type_event
import com.promenar.infinity.resources.kg_type_item
import com.promenar.infinity.resources.kg_type_location
import com.promenar.infinity.resources.kg_type_organization
import com.promenar.infinity.resources.kg_type_other
import com.promenar.infinity.resources.kg_type_person
import com.promenar.infinity.ui.theme.InfinityKgEntityDark
import com.promenar.infinity.ui.theme.InfinityKgEntityLight
import com.promenar.infinity.ui.theme.infinityDomainColors
import org.jetbrains.compose.resources.StringResource

/** 图谱实体类型：节点统一为圆形，类型只由颜色与内部图标区分。顺序与 [InfinityKgEntityDark] 对应。 */
enum class KgEntityKind(val icon: ImageVector, val label: StringResource) {
    PERSON(Icons.Rounded.Person, Res.string.kg_type_person),
    ORGANIZATION(Icons.Rounded.Groups, Res.string.kg_type_organization),
    LOCATION(Icons.Rounded.Place, Res.string.kg_type_location),
    EVENT(Icons.Rounded.Event, Res.string.kg_type_event),
    ITEM(Icons.Rounded.Category, Res.string.kg_type_item),
    CONCEPT(Icons.Rounded.Lightbulb, Res.string.kg_type_concept),
    DOCUMENT(Icons.Rounded.Description, Res.string.kg_type_document),
    OTHER(Icons.Rounded.Hub, Res.string.kg_type_other);

    companion object {
        /** 抽取提示词约定的类型名；旧数据中的近义写法归并，未知类型归为“其它”。 */
        fun of(type: String): KgEntityKind = when (type.trim().lowercase()) {
            "person", "people", "character" -> PERSON
            "organization", "organisation", "org", "group", "company", "team" -> ORGANIZATION
            "location", "place", "city", "region" -> LOCATION
            "event" -> EVENT
            "item", "technology", "tool", "product", "object", "artifact" -> ITEM
            "concept" -> CONCEPT
            "document", "file" -> DOCUMENT
            else -> OTHER
        }
    }
}

@Composable
@ReadOnlyComposable
fun kgEntityPalette(): List<Color> =
    if (MaterialTheme.infinityDomainColors.isDark) InfinityKgEntityDark else InfinityKgEntityLight

fun List<Color>.of(kind: KgEntityKind): Color = this[kind.ordinal]

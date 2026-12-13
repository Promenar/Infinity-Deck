package com.promenar.infinity.ui.rag.canvas

import androidx.annotation.StringRes
import com.promenar.infinity.R

/** Android 兼容资源 ID 映射；跨端代码请直接使用 [KgEntityKind.label]。 */
@get:StringRes
val KgEntityKind.labelRes: Int
    get() = when (this) {
        KgEntityKind.PERSON -> R.string.kg_type_person
        KgEntityKind.ORGANIZATION -> R.string.kg_type_organization
        KgEntityKind.LOCATION -> R.string.kg_type_location
        KgEntityKind.EVENT -> R.string.kg_type_event
        KgEntityKind.ITEM -> R.string.kg_type_item
        KgEntityKind.CONCEPT -> R.string.kg_type_concept
        KgEntityKind.DOCUMENT -> R.string.kg_type_document
        KgEntityKind.OTHER -> R.string.kg_type_other
    }

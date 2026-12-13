package com.promenar.infinity.data.rag

import android.content.ContentResolver
import android.net.Uri

fun DocumentImporter.extractWord(uri: Uri, resolver: ContentResolver): String =
    extractWord { resolver.openInputStream(uri) }

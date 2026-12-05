package com.promenar.infinity.data.story.interop

object StoryMacroExpander {
    fun expand(template: String, characterName: String, userName: String): String = buildString(template.length) {
        var offset = 0
        while (offset < template.length) {
            when {
                template[offset] == '{' && template.regionMatches(offset, "{{char}}", 0, 8, ignoreCase = true) -> {
                    append(characterName)
                    offset += 8
                }
                template[offset] == '{' && template.regionMatches(offset, "{{user}}", 0, 8, ignoreCase = true) -> {
                    append(userName)
                    offset += 8
                }
                else -> append(template[offset++])
            }
        }
    }
}

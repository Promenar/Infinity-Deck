package com.promenar.infinity.data.skills

/** 判断路径是否落在内置技能虚拟目录 `/.infinity/builtin-skills/...` 下。 */
internal fun isBuiltinSkillVirtualPath(path: String): Boolean {
    val segments = path.replace('\\', '/').split('/').filter(String::isNotEmpty)
    return segments.zipWithNext().any { (parent, child) ->
        parent.equals(".infinity", ignoreCase = true) && child.equals("builtin-skills", ignoreCase = true)
    }
}

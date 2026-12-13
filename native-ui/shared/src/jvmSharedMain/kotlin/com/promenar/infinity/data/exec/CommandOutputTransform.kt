package com.promenar.infinity.data.exec

import com.promenar.infinity.domain.tool.ToolOutputStream

/** 在进入日志、实时输出和有界收集器之前处理完整分块。 */
class CommandOutputTransform(
    val accept: (ToolOutputStream, String) -> String,
    val finish: (ToolOutputStream) -> String,
    val snapshot: (String) -> String,
    /** 终端规范化可能重新拼出秘密，因此日志使用独立流状态。 */
    val normalized: (() -> CommandOutputTransform)? = null,
    val normalizationTailChars: Int = 0,
)

package com.promenar.infinity.data.script

import com.promenar.infinity.domain.script.ScriptFailure
import com.promenar.infinity.domain.script.ScriptLimits

internal object ScriptWire {
    const val HELLO = 1
    const val READY = 2
    const val EXECUTE = 3
    const val RESULT = 4
    const val CAPABILITY = 5
    const val CAPABILITY_RESULT = 6
    const val TERMINATE = 7
    /** 隔离进程 → 主进程：合并后的运行中输出，payload 为 `[{"fd":1,"d":"..."}]`，只用于展示。 */
    const val OUTPUT = 8

    fun checkPayload(payload: String) {
        if (payload.toByteArray(Charsets.UTF_8).size > ScriptLimits.IPC_BYTES) throw ScriptFailure("IPC_LIMIT", "能力消息超过 Binder 大小上限")
    }
}

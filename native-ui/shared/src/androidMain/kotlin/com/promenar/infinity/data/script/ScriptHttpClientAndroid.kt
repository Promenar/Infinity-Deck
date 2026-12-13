package com.promenar.infinity.data.script

import com.promenar.infinity.data.tailnet.TailnetRouting

internal actual fun platformScriptTailnetRunning(routing: TailnetRouting): Boolean =
    (routing as? com.promenar.infinity.data.tailnet.TailnetController)?.state?.value?.phase == com.promenar.infinity.data.tailnet.TailnetPhase.RUNNING

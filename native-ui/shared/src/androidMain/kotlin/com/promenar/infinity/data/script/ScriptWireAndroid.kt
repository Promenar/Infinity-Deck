package com.promenar.infinity.data.script

import android.os.Bundle
import android.os.Message
import android.os.Messenger

internal fun ScriptWire.send(to: Messenger, type: Int, invocation: String = "", call: Int = 0, payload: String = "", replyTo: Messenger? = null) {
        checkPayload(payload)
        to.send(Message.obtain(null, type).apply {
            data = Bundle().apply {
                putString("invocation", invocation)
                putInt("call", call)
                putString("payload", payload)
            }
            this.replyTo = replyTo
        })
    }

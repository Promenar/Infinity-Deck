package com.promenar.infinity.data.local.db

const val THEATER_SENTINEL_AGENT_ID = "__theater__"
const val THEATER_SESSION_MODE = "theater"
internal const val SINGLE_SESSION_PREDICATE = "(session_mode IS NULL OR session_mode = 'single')"
internal const val NON_SINGLE_SESSION_IDS = "SELECT id FROM sessions WHERE NOT $SINGLE_SESSION_PREDICATE"

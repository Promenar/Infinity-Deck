package com.promenar.infinity.data.files

import com.promenar.infinity.data.local.db.entity.SessionEntity

internal fun isSystemSession(session: SessionEntity) = session.agentId == "__system__"

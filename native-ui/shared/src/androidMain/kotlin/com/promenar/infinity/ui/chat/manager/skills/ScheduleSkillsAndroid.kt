package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.schedule.DefaultScheduledTaskController
import com.promenar.infinity.domain.ports.ScheduledTaskPort
import com.promenar.infinity.domain.schedule.ScheduleCreateArgs
import com.promenar.infinity.domain.schedule.ScheduledTaskController
import com.promenar.infinity.ui.chat.manager.registry.SkillRegistry

fun scheduleSkillRegistry(controller: DefaultScheduledTaskController): SkillRegistry =
    scheduleSkillRegistry(object : ScheduledTaskPort, ScheduledTaskController by controller {
        override suspend fun create(sessionId: String, args: ScheduleCreateArgs) = controller.create(sessionId, args)
        override suspend fun list(sessionId: String) = controller.list(sessionId)
        override suspend fun pauseForSession(sessionId: String, id: String) = controller.pauseForSession(sessionId, id)
        override suspend fun resumeForSession(sessionId: String, id: String) = controller.resumeForSession(sessionId, id)
        override suspend fun deleteForSessionTask(sessionId: String, id: String) = controller.deleteForSessionTask(sessionId, id)
    })

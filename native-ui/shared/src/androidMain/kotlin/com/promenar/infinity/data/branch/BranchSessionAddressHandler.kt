package com.promenar.infinity.data.branch

import com.promenar.infinity.ui.chat.manager.registry.SkillExecutionContext
import com.promenar.infinity.ui.chat.manager.skills.SessionAddressHandler
import kotlinx.serialization.json.JsonObject

class BranchSessionAddressHandler(private val service: () -> BranchSessionService) : SessionAddressHandler {
    override fun accepts(id: String) = !id.startsWith("sa_")
    override suspend fun execute(operation: String, id: String, args: JsonObject, context: SkillExecutionContext) =
        service().address(operation, id, args, context)
}

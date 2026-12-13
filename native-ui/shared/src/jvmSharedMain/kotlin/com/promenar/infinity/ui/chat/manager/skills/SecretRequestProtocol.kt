package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.git.remote.GitCredentialHost
import com.promenar.infinity.data.secret.SecretIoFailure
import com.promenar.infinity.domain.secret.*
import com.promenar.infinity.domain.tool.interactiveWait
import kotlinx.serialization.json.*

internal object SecretRequestProtocol {
    fun validPurpose(value: String) = value.isNotBlank() && value.length <= SecretIoLimits.MAX_PURPOSE_CHARS

    fun decode(arguments: String): SecretInputRequest = try {
        val root = Json.parseToJsonElement(arguments) as? JsonObject ?: throw SecretIoFailure("SECRET_INVALID_ARGUMENTS")
        val wait = root.interactiveWait()
        val raw = Json.decodeFromJsonElement<SecretInputRequest>(root).copy(wait = wait)
        if (!validPurpose(raw.purpose)) throw SecretIoFailure("SECRET_INVALID_ARGUMENTS")
        val destination = when (val d = raw.destination) {
            is SecretDestination.GitCredential -> d.copy(host = GitCredentialHost.normalize(d.host)
                ?: throw SecretIoFailure("SECRET_INVALID_GIT_HOST")).also {
                if (it.username != null && (it.username.isBlank() || it.username.length > 256 || it.username.any { c -> c.isWhitespace() || c.isISOControl() || c == ':' }))
                    throw SecretIoFailure("SECRET_INVALID_USERNAME")
            }
            is SecretDestination.SessionEnv -> d.also { if (!SecretIoLimits.SLOT_NAME.matches(it.name)) throw SecretIoFailure("SECRET_INVALID_SLOT_NAME") }
            is SecretDestination.SshHost -> d.also { if (it.hostId.isBlank()) throw SecretIoFailure("SECRET_INVALID_ARGUMENTS") }
            is SecretDestination.ProviderApiKey -> d.also { if (it.providerId.isBlank()) throw SecretIoFailure("SECRET_INVALID_ARGUMENTS") }
            is SecretDestination.JobInput -> d.also { if (it.jobId.isBlank()) throw SecretIoFailure("SECRET_INVALID_ARGUMENTS") }
        }
        raw.copy(destination = destination)
    } catch (failure: SecretIoFailure) { throw failure
    } catch (_: Exception) { throw SecretIoFailure("SECRET_INVALID_ARGUMENTS") }

    fun failure(code: String) = buildJsonObject {
        put("status", "error"); put("error_code", code)
        put("message", "保密信息请求未执行，请检查参数或去向后重试。")
    }.toString()
}

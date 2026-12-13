package com.promenar.infinity.data.secret

import com.promenar.infinity.data.git.remote.GitCredentialStore
import com.promenar.infinity.data.jobs.BackgroundJobManager
import com.promenar.infinity.data.jobs.BackgroundJobRecord
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.ssh.SshHostStore
import com.promenar.infinity.domain.jobs.BackgroundJobRunner

class DefaultSecretDestinationWriter(
    git: () -> GitCredentialStore,
    hosts: SshHostStore,
    provider: () -> ProviderManager,
    jobs: () -> BackgroundJobManager,
    vault: SessionSecretVault,
    githubLoginAvailable: Boolean = true,
) : SecretDestinationWriter by SecretDestinationWriterCore(
    git,
    hosts,
    { ProviderDestinations(provider()) },
    { JobDestinations(jobs()) },
    vault,
    githubLoginAvailable,
)

private class ProviderDestinations(private val manager: ProviderManager) : SecretProviderDestinations {
    override fun find(id: String): SecretProviderDestination? = manager.getProviderSummary(id)?.let {
        SecretProviderDestination(it.name, it.protocolType !is ProtocolType.Google_VertexAI)
    }

    override fun idsNamed(name: String): List<String> {
        val providers = manager.providers.value.ifEmpty {
            manager.loadProviders()
            manager.providers.value
        }
        return providers.filter { it.name.equals(name, ignoreCase = true) }.map { it.id }
    }

    override suspend fun replaceApiKey(id: String, value: ByteArray) = manager.replaceApiKey(id, value)
}

private class JobDestinations(private val manager: BackgroundJobManager) : SecretJobDestinations {
    override suspend fun list(sessionId: String): List<SecretJobDestination> = manager.list(sessionId).map {
        SecretJobDestination(it.id, it.title, it.summary, it.running, it.runnerKind == BackgroundJobRunner.LINUX)
    }

    override suspend fun input(sessionId: String, jobId: String, value: ByteArray) {
        manager.input(sessionId, jobId, value)
    }
}

internal fun jobInputLabel(jobId: String, job: BackgroundJobRecord?): String =
    secretJobInputLabel(jobId, job?.title, job?.summary)

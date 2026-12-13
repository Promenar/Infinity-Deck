package com.promenar.infinity.data.exec

internal fun GitRepositoryGuard(translator: HostToolPathTranslator): GitRepositoryGuard =
    GitRepositoryGuard(translator.roots, HostToolPathTranslator.forHost(translator.roots)::path, translator::path)

internal fun GitRepositoryGuard.environment(command: HostToolPathTranslator.Command): Map<String, String> =
    environment(command.directory, command.arguments)

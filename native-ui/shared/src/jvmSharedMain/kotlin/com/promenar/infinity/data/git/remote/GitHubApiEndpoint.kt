package com.promenar.infinity.data.git.remote

interface GitHubApiEndpoint : AutoCloseable {
    fun start()
}

internal const val GITHUB_GUEST_SOCKET = "/run/infinity/gh/gh.sock"

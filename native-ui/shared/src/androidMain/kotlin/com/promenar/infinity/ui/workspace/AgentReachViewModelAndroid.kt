package com.promenar.infinity.ui.workspace

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.exec.PackagedPython
import com.promenar.infinity.data.termux.TermuxPreferences
import com.promenar.infinity.distribution.DistributionCapabilities
import kotlinx.coroutines.flow.map

internal fun AgentReachViewModel.Companion.factory(
    application: Application,
    sessionId: String,
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val app = application as InfinityApplication
        val preferences = app.getSharedPreferences("infinity_settings", Context.MODE_PRIVATE)
        return AgentReachViewModel(
            resolveWorkspace = { app.sessionWorkspaceResolver.resolve(sessionId) },
            mounts = app.externalFolderManager.observeMounts(sessionId),
            sshHostCount = app.sshHostStore.observeHosts().map { it.size },
            network = app.agentNetworkAccess.snapshot,
            pythonAvailable = { PackagedPython.from(app).isAvailable },
            termuxEnabled = { TermuxPreferences.isEnabled(preferences) },
            termuxAvailability = { app.termuxRuntime.availability() },
            sideload = DistributionCapabilities.channel == "sideload",
            runModeFlow = app.sessionRunModes.observe(sessionId).map { it.mode },
        ) as T
    }
}

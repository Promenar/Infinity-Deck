package com.promenar.infinity.data.local.inference

actual object LocalInferenceRuntimePlatform {
    actual fun isSupportedAbi(): Boolean = LocalHardwareProfile.isAppleSiliconMac()

    actual fun defaultAvailable(): Boolean {
        val hostBuildAvailable = LocalInferenceRuntimeGate.registeredHostBuildAvailability() ?: true
        return hostBuildAvailable && isSupportedAbi()
    }
}

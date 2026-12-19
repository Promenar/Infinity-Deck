package com.promenar.infinity.data.local.inference

import android.os.Process
import com.promenar.infinity.platform.PlatformCapabilitiesRegistry

actual object LocalInferenceRuntimePlatform {
    actual fun isSupportedAbi(): Boolean = Process.is64Bit()

    actual fun defaultAvailable(): Boolean {
        val hostBuildAvailable = LocalInferenceRuntimeGate.registeredHostBuildAvailability()
            ?: if (PlatformCapabilitiesRegistry.isRegistered) {
                PlatformCapabilitiesRegistry.current().supportsLocalGgufInference
            } else {
                true
            }
        return hostBuildAvailable && isSupportedAbi()
    }
}

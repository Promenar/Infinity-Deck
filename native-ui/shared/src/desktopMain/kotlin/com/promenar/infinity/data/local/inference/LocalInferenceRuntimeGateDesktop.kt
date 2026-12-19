package com.promenar.infinity.data.local.inference

internal actual object LocalInferenceRuntimePlatform {
    actual fun isSupportedAbi(): Boolean = LocalHardwareProfile.isAppleSiliconMac()

    actual fun defaultAvailable(): Boolean = isSupportedAbi()
}

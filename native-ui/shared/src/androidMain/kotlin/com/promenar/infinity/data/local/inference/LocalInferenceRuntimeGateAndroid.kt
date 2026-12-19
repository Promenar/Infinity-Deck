package com.promenar.infinity.data.local.inference

import android.os.Process
import com.promenar.infinity.distribution.AppBuildInfo

internal actual object LocalInferenceRuntimePlatform {
    actual fun isSupportedAbi(): Boolean = Process.is64Bit()

    actual fun defaultAvailable(): Boolean =
        AppBuildInfo.localInferenceAvailable && isSupportedAbi()
}

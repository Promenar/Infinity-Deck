package com.promenar.infinity.data.exec

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.domain.linux.LinuxInstallOptions
import com.promenar.infinity.domain.linux.LinuxOptionalPackage
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.ui.developer.DeveloperModeStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile

/** 仅限单独的实验应用 ID。常规调试、日常签名应用和普通设备套件不会改变任何设置。 */
@RunWith(AndroidJUnit4::class)
class ExecutionLabDeviceTest {
    @Test fun prepareIsolatedRuntime() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<InfinityApplication>()
        val bare = app.packageName == "com.promenar.infinity.debug.barelab"
        assumeTrue(bare || app.packageName == "com.promenar.infinity.debug.linuxlab")
        if (bare) {
            check(app.applicationInfo.splitSourceDirs.isNullOrEmpty())
            ZipFile(app.applicationInfo.sourceDir).use { apk ->
                check(apk.entries().asSequence().none {
                    it.name.contains("libnxproot") || it.name.contains("alpine-minirootfs")
                })
            }
            check(File(app.applicationInfo.nativeLibraryDir).listFiles().orEmpty().none { it.name.contains("proot") })
            check(!app.linux.paths.rootfs.exists())
        } else {
            val runtime = app.linux.runtime
            delay(1800)
            if (runtime.state.value !is LinuxRuntimeState.Ready) {
                runtime.startInstall(LinuxInstallOptions(optionalPackages = setOf(
                    LinuxOptionalPackage.PYTHON3, LinuxOptionalPackage.NODEJS, LinuxOptionalPackage.GIT,
                )))
                val end = withTimeout(300_000) { runtime.state.first { it !is LinuxRuntimeState.Installing } }
                check(end is LinuxRuntimeState.Ready) { end.javaClass.simpleName }
            }
        }
        DeveloperModeStore.get(app).setEnabled(true)
        DeveloperModeStore.get(app).setAdbBridgeEnabled(true)
    }
}

package com.promenar.infinity.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class FileIdentityTest {
    @Test fun reserveOnlyTheFinalShortExtensionWithoutChangingItsCase() {
        assertEquals(".PDF", reservedFileExtension("方案.归档.PDF"))
        assertEquals(".gz", reservedFileExtension("release.tar.gz"))
        assertEquals(".a", reservedFileExtension("a.a"))
        assertEquals(".123456", reservedFileExtension("a.123456"))
    }

    @Test fun leaveHiddenFilesAndLongEndingsIntact() {
        listOf(".hidden", "a.", "a.1234567", "", "目录").forEach {
            assertEquals("", reservedFileExtension(it))
        }
    }
}

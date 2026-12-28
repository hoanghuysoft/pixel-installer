package com.techfox.pixelinstaller.presentation.reliability

import com.techfox.pixelinstaller.presentation.reliability.data.CrashAiAnalyzer
import com.techfox.pixelinstaller.presentation.reliability.data.CrashRepository
import com.techfox.pixelinstaller.presentation.reliability.model.CrashEntry
import com.techfox.pixelinstaller.presentation.reliability.model.CrashType
import com.techfox.pixelinstaller.presentation.reliability.util.CrashPermissionsHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashRepositoryTest {

    @Test
    fun parsePackageName_readsProcessFirstLine() {
        val log = """
            Process: com.example.myapp
            PID: 1234
            java.lang.NullPointerException: boom
        """.trimIndent()
        assertEquals("com.example.myapp", CrashRepository.parsePackageName(log))
    }

    @Test
    fun parsePackageName_skipsRawBinaryPathInProcess() {
        val log = """
            Process: /system/bin/surfaceflinger
            Cmdline: com.example.fallback
        """.trimIndent()
        assertNull(CrashRepository.parsePackageName(log))
    }

    @Test
    fun parsePackageName_readsCmdlineForNativeCrash() {
        val log = """
            Build fingerprint: google/pixel
            Cmdline: com.example.nativeapp
            signal 11 (SIGSEGV)
        """.trimIndent()
        assertEquals("com.example.nativeapp", CrashRepository.parsePackageName(log))
    }

    @Test
    fun parsePackageName_fallsBackToPackageLine() {
        val log = """
            Flags: 0x123
            Package: com.example.pkgapp v100 (1.0.0)
        """.trimIndent()
        assertEquals("com.example.pkgapp", CrashRepository.parsePackageName(log))
    }

    @Test
    fun parsePackageName_returnsNullWhenUnrecognized() {
        assertNull(CrashRepository.parsePackageName("nothing useful here"))
        assertNull(CrashRepository.parsePackageName(""))
    }

    @Test
    fun groupByApp_groupsAndSortsNewestFirst() {
        val entries = listOf(
            CrashEntry("com.a", "App A", CrashType.JAVA, 100L, "line1\nline2"),
            CrashEntry("com.b", "App B", CrashType.ANR, 300L, "anr1"),
            CrashEntry("com.a", "App A", CrashType.NATIVE, 200L, "native1"),
        )
        val groups = CrashRepository.groupByApp(entries)
        assertEquals(2, groups.size)
        assertEquals("com.b", groups[0].packageName)
        assertEquals(1, groups[0].count)
        assertEquals("com.a", groups[1].packageName)
        assertEquals(2, groups[1].count)
        assertEquals(200L, groups[1].crashes.first().timeMillis)
        assertEquals(CrashType.NATIVE, groups[1].crashes.first().type)
    }

    @Test
    fun previewSnippet_returnsUpToThreeTrimmedNonEmptyLines() {
        val entry = CrashEntry(
            packageName = "com.a",
            appName = "App A",
            type = CrashType.JAVA,
            timeMillis = 1L,
            text = "\n  line 1  \n\n  line 2\nline 3\nline 4\n",
        )
        assertEquals("line 1\nline 2\nline 3", entry.previewSnippet)
    }

    @Test
    fun adbCommands_formatCorrectly() {
        assertEquals(
            "adb shell pm grant com.techfox.pixelinstaller android.permission.READ_LOGS",
            CrashPermissionsHelper.adbCommand(
                "com.techfox.pixelinstaller",
                CrashPermissionsHelper.READ_LOGS,
            ),
        )
        val all = CrashPermissionsHelper.allAdbCommands("com.techfox.pixelinstaller")
        assertTrue(all.contains(CrashPermissionsHelper.READ_LOGS))
        assertTrue(all.contains(CrashPermissionsHelper.READ_DROPBOX_DATA))
        assertTrue(all.contains(CrashPermissionsHelper.PACKAGE_USAGE_STATS))
    }

    @Test
    fun aiPrompt_includesMetadataAndTruncatesLog() {
        val longLog = "x".repeat(CrashAiAnalyzer.MAX_LOG_CHARS + 500)
        val prompt = CrashAiAnalyzer.buildPrompt(
            packageName = "com.example.app",
            crashType = "Native",
            crashLog = longLog,
            replyLanguage = "Vietnamese",
        )
        assertTrue(prompt.contains("com.example.app"))
        assertTrue(prompt.contains("Native"))
        assertTrue(prompt.contains("Vietnamese"))
        assertTrue(prompt.contains("Root cause"))
        assertTrue(prompt.contains("Where it happens"))
        assertTrue(prompt.contains("Suggested fix"))
        val codeBlock = prompt.substringAfter("```\n").substringBefore("\n```")
        assertNotNull(codeBlock)
        assertEquals(CrashAiAnalyzer.MAX_LOG_CHARS, codeBlock.length)
    }
}

package com.oni3xe.oniganic

import com.oni3xe.oniganic.chromekit.Tokens
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromekitPinTest {
    @Test
    fun tokensMatchTheKit() {
        assertEquals(File("..", "chromekit.version").readText().trim(), Tokens.VERSION)
        assertEquals(0f, Tokens.Shape.CORNER_RADIUS_DP)
    }

    @Test
    fun submoduleIsPinnedToChromekitV152() {
        val proc = ProcessBuilder("git", "-C", File("..", "chromekit").absolutePath, "rev-parse", "HEAD").redirectErrorStream(true).start()
        val sha = proc.inputStream.bufferedReader().readText().trim()
        assertEquals(0, proc.waitFor())
        assertEquals("e516e5edb440bca4bdfdf2f8bba55f42b5a5cc6b", sha)
        assertTrue(File("..", ".gitmodules").readText().contains("https://github.com/Oni3xe/ChromeKit.git"))
    }

    @Test
    fun manifestIsOffline() {
        val m = File("src/main/AndroidManifest.xml").readText()
        val requested = Regex("""<uses-permission android:name="([^"]+)" />""").findAll(m).map { it.groupValues[1] }.toSet()
        assertFalse(requested.contains("android.permission.INTERNET"))
        assertFalse(requested.any { it.contains("STORAGE") })
        assertTrue(m.contains("""android:name="android.permission.INTERNET" tools:node="remove""""))
    }
}

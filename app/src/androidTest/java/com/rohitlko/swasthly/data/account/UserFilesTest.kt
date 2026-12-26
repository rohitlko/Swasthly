package com.rohitlko.swasthly.data.account

import androidx.core.net.toUri
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UserFilesTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val files = AndroidUserFiles(context)

    @Test
    fun replacesWhatWasInTheFileAndReportsProblems() = runBlocking {
        val file = File(context.cacheDir, "export-test.json").apply { writeText("something much longer than before") }
        try {
            assertTrue(files.write(file.toUri().toString(), "{\"name\": \"दाल\"}"))
            assertEquals("{\"name\": \"दाल\"}", file.readText())
        } finally {
            file.delete()
        }
        val missing = File(context.cacheDir, "no-such-folder/file.json").toUri().toString()
        assertFalse(files.write(missing, "x"))
        files.remove(missing) // Must not crash.
    }
}

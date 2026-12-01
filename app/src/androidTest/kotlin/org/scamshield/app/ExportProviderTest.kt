package org.scamshield.app

import android.content.Intent
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class ExportProviderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val recipient = Uri.parse("content://org.scamshield.app.test.images")
    private fun fixture(): Pair<Uri, File> {
        val token = UUID.randomUUID().toString()
        val file = File(ExportAccess.root(context), "$token/bundle.zip")
        file.parentFile!!.mkdirs(); file.writeText("synthetic export fixture only")
        return ExportAccess.register(context, token) to file
    }
    private fun recipientCan(uri: Uri, write: Boolean = false): Boolean = context.contentResolver.call(recipient,
        if (write) "write-export" else "read-export", uri.toString(), null)!!.getBoolean("allowed")
    @After fun clear() { ExportAccess.clear(context) }
    @Test fun separateRecipientGetsOnlyExplicitReadGrantAndRevocationWorks() {
        val (uri, file) = fixture()
        assertFalse(recipientCan(uri))
        context.grantUriPermission("org.scamshield.app.test", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        assertTrue(recipientCan(uri))
        assertFalse(recipientCan(uri, write = true))
        assertFalse(recipientCan(uri.buildUpon().appendPath("sibling").build()))
        ExportAccess.revoke(context, uri)
        assertFalse(recipientCan(uri)); assertFalse(file.exists())
    }
    @Test fun startupCleanupRevokesOldUrisAndRemovesTemporaryCopies() {
        val (uri, file) = fixture()
        context.grantUriPermission("org.scamshield.app.test", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ExportAccess.clear(context)
        assertFalse(ExportAccess.allowed(uri)); assertFalse(recipientCan(uri)); assertFalse(file.exists())
    }
}

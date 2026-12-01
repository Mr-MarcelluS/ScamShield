package org.scamshield.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import org.scamshield.core.isIncidentId

/** No persisted grants registry: a process restart fails closed and removes all previous archives. */
object ExportAccess {
    private val deadlines = org.scamshield.core.ExpiringGrantRegistry(SystemClock::elapsedRealtime)
    private val handler = Handler(Looper.getMainLooper())
    const val TTL_MS = 15 * 60 * 1000L
    fun root(context: Context) = File(context.cacheDir, "reviewed-exports")
    @Synchronized fun register(context: Context, token: String): Uri {
        require(isIncidentId(token))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", File(root(context), "$token/bundle.zip"))
        deadlines.register(uri.toString())
        handler.postDelayed({ try { revoke(context.applicationContext, uri) } catch (_: IOException) { /* Revoked first; retry cleanup on startup. */ } }, TTL_MS)
        return uri
    }
    @Synchronized fun allowed(uri: Uri): Boolean = deadlines.allows(uri.toString())
    @Synchronized fun revoke(context: Context, uri: Uri) {
        deadlines.remove(uri.toString())
        context.revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val parts = uri.pathSegments
        if (parts.size == 3 && parts[0] == "exports" && isIncidentId(parts[1]) && parts[2] == "bundle.zip") removeDirectory(root(context), parts[1])
    }
    @Synchronized fun clear(context: Context) {
        deadlines.keys().forEach { uri -> context.revokeUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        deadlines.clear()
        val root = root(context)
        if (!root.exists()) return
        (root.listFiles() ?: throw IOException()).forEach { directory ->
            if (!isIncidentId(directory.name)) throw IOException()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", File(directory, "bundle.zip"))
            context.revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            removeDirectory(root, directory.name)
        }
    }
    private fun removeDirectory(root: File, token: String) {
        val directory = File(root, token)
        if (!directory.exists()) return
        if (directory.canonicalFile.parentFile != root.canonicalFile) throw IOException()
        (directory.listFiles() ?: throw IOException()).forEach { file ->
            if (file.name !in setOf("bundle.zip", "bundle.part") || file.canonicalFile.parentFile != directory.canonicalFile || !file.delete()) throw IOException()
        }
        if (!directory.delete()) throw IOException()
    }
}
class ExpiringExportProvider : FileProvider() {
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r" || !ExportAccess.allowed(uri)) throw FileNotFoundException("Export unavailable or expired")
        return super.openFile(uri, mode) ?: throw FileNotFoundException("Export unavailable")
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        if (!ExportAccess.allowed(uri)) throw SecurityException("Export unavailable or expired")
        return super.query(uri, projection, selection, selectionArgs, sortOrder)
    }
    override fun getType(uri: Uri): String {
        if (!ExportAccess.allowed(uri)) throw SecurityException("Export unavailable or expired")
        return "application/zip"
    }
}
class ScamShieldApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try { ExportAccess.clear(this) } catch (_: IOException) { /* Registry is empty; old files cannot be opened through the provider. */ }
    }
}

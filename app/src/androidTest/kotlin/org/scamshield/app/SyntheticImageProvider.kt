package org.scamshield.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.FileNotFoundException

/** Test APK only, serves no filesystem paths or user data. */
class SyntheticImageProvider : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri) = "image/png"
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (uri.path != "/synthetic.png" || mode != "r") throw FileNotFoundException()
        val pipe = ParcelFileDescriptor.createPipe()
        Thread {
            ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { out ->
                val bitmap = Bitmap.createBitmap(2,2,Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.CYAN)
                bitmap.compress(Bitmap.CompressFormat.PNG,100,out)
                bitmap.recycle()
            }
        }.start()
        return pipe[0]
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
}

package org.scamshield.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Test APK only. Java avoids depending on the target APK's Kotlin runtime in this separate process. */
public final class SyntheticImageProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "image/png"; }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"/synthetic.png".equals(uri.getPath()) || !"r".equals(mode)) throw new FileNotFoundException();
        final ParcelFileDescriptor[] pipe;
        try { pipe = ParcelFileDescriptor.createPipe(); }
        catch (IOException error) { throw new FileNotFoundException(); }
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
                try (ParcelFileDescriptor.AutoCloseOutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) {
                    bitmap.eraseColor(Color.CYAN);
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                } catch (IOException ignored) {
                    // Test fixture consumer may cancel; no private data or raw exception logging.
                } finally { bitmap.recycle(); }
            }
        }).start();
        return pipe[0];
    }
    @Override public android.os.Bundle call(String method, String arg, android.os.Bundle extras) {
        android.os.Bundle result = new android.os.Bundle();
        boolean allowed = false;
        if (("read-export".equals(method) || "write-export".equals(method)) && arg != null) {
            Uri uri = Uri.parse(arg);
            if ("org.scamshield.app.exports".equals(uri.getAuthority())) {
                try (ParcelFileDescriptor file = getContext().getContentResolver().openFileDescriptor(uri, "write-export".equals(method) ? "w" : "r")) {
                    allowed = file != null;
                } catch (Exception ignored) { allowed = false; }
            }
        }
        result.putBoolean("allowed", allowed);
        return result;
    }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
}

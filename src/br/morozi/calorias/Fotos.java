package br.morozi.calorias;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

/** Empresta à câmera um único arquivo, no cache do app, para ela gravar a foto. */
public class Fotos extends ContentProvider {
    static final Uri URI = Uri.parse("content://br.morozi.calorias.fotos/foto.jpg");

    static File arquivo(android.content.Context c) { return new File(c.getCacheDir(), "camera.jpg"); }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return "image/jpeg"; }
    @Override public ParcelFileDescriptor openFile(Uri u, String modo) throws FileNotFoundException {
        if (!URI.equals(u)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(arquivo(getContext()), ParcelFileDescriptor.parseMode(modo));
    }
    @Override public Cursor query(Uri u, String[] a, String b, String[] c, String d) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String a, String[] b) { return 0; }
    @Override public int update(Uri u, ContentValues v, String a, String[] b) { return 0; }
}

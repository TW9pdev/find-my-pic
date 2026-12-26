package fr.tw9p.findmeme;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.util.*;

/** What the app knows about each image, kept on the phone. An unreadable image is stored without a vector, so it is not retried forever. */
final class Base extends SQLiteOpenHelper {
    interface Chaque { void image(long id, String texte, short[] vec, byte[] coul); }
    Base(Context c) { super(c, new java.io.File(c.getNoBackupFilesDir(), "images.db").getPath(), null, 2); setWriteAheadLoggingEnabled(true); }
    @Override public void onCreate(SQLiteDatabase d) { d.execSQL("CREATE TABLE image(id INTEGER PRIMARY KEY, modif INTEGER NOT NULL, texte TEXT NOT NULL, vec BLOB, coul BLOB, lu INTEGER NOT NULL DEFAULT 1)"); }
    @Override public void onUpgrade(SQLiteDatabase d, int a, int b) { if (a < 2) d.execSQL("ALTER TABLE image ADD COLUMN lu INTEGER NOT NULL DEFAULT 1"); }
    /** Images already seen whose text has not been read yet. */
    List<Long> aLire() { List<Long> r = new ArrayList<>(); try (Cursor c = getReadableDatabase().rawQuery("SELECT id FROM image WHERE lu = 0", null)) { while (c.moveToNext()) r.add(c.getLong(0)); } return r; }
    void ecrire(long id, String texte) { ContentValues v = new ContentValues(); v.put("texte", texte); v.put("lu", 1); getWritableDatabase().update("image", v, "id=?", new String[]{Long.toString(id)}); }
    Map<Long, Long> connues() { Map<Long, Long> r = new HashMap<>(); try (Cursor c = getReadableDatabase().rawQuery("SELECT id, modif FROM image", null)) { while (c.moveToNext()) r.put(c.getLong(0), c.getLong(1)); } return r; }
    Set<Long> illisibles() { Set<Long> r = new HashSet<>(); try (Cursor c = getReadableDatabase().rawQuery("SELECT id FROM image WHERE vec IS NULL", null)) { while (c.moveToNext()) r.add(c.getLong(0)); } return r; }
    void lire(Chaque f) { try (Cursor c = getReadableDatabase().rawQuery("SELECT id, texte, vec, coul FROM image WHERE vec IS NOT NULL", null)) { while (c.moveToNext()) { ShortBuffer s = ByteBuffer.wrap(c.getBlob(2)).asShortBuffer(); short[] v = new short[s.remaining()]; s.get(v); f.image(c.getLong(0), c.getString(1), v, c.getBlob(3)); } } }
    void garder(long id, long modif, short[] vec, byte[] coul) {
        ContentValues v = new ContentValues(); v.put("id", id); v.put("modif", modif); v.put("texte", ""); v.put("lu", vec == null ? 1 : 0); if (vec != null) { ByteBuffer b = ByteBuffer.allocate(vec.length * 2); b.asShortBuffer().put(vec); v.put("vec", b.array()); v.put("coul", coul); }
        getWritableDatabase().insertWithOnConflict("image", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }
    void oublier(Collection<Long> ids) { SQLiteDatabase d = getWritableDatabase(); d.beginTransaction(); try { for (long i : ids) d.delete("image", "id=?", new String[]{Long.toString(i)}); d.setTransactionSuccessful(); } finally { d.endTransaction(); } }
}

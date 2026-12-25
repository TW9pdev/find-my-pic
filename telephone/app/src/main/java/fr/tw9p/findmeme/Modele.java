package fr.tw9p.findmeme;

import static fr.tw9p.findmeme.Langue.t;
import ai.onnxruntime.*;
import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.util.*;

/** SigLIP 2 on the phone: an image or a sentence becomes 768 numbers that can be compared. */
final class Modele {
    private static final String VERSION = "modele-1"; private static final int T = 224;
    private static final String[] FICHIERS = {"mots.bin", "texte.bin", "texte.onnx", "image.onnx"}; private static final long[] TAILLES = {8237688, 148843008, 57169155, 63267466};
    private final File dossier; private final OrtEnvironment env = OrtEnvironment.getEnvironment(); private Decoupeur decoupeur; private final float[] commun = new float[Recherche.DIM]; private final Context c; private OrtSession texte, image;
    volatile long msTexte;

    Modele(Context c) { try { env.setTelemetry(false); } catch (OrtException e) { android.util.Log.w("FindMeme", "statistiques", e); } this.c = c; dossier = new File(c.getNoBackupFilesDir(), VERSION); calcul = c.getSharedPreferences("calcul", 0).getString("mesure", ""); }
    boolean present() { for (int i = 0; i < FICHIERS.length; i++) if (new File(dossier, FICHIERS[i]).length() != TAILLES[i]) return false; return true; }
    /** Copies the model out of the full APK, once. An edition without the model keeps the one already in place. */
    void installer(Context c) throws IOException {
        dossier.mkdirs(); byte[] b = new byte[1 << 20];
        for (int i = 0; i < FICHIERS.length; i++) {
            File f = new File(dossier, FICHIERS[i]), t = new File(dossier, FICHIERS[i] + ".tmp"); if (f.length() == TAILLES[i]) continue;
            try (InputStream e = c.getAssets().open(FICHIERS[i]); FileOutputStream s = new FileOutputStream(t)) { for (int n; (n = e.read(b)) > 0; ) s.write(b, 0, n); s.getFD().sync(); }
            if (t.length() != TAILLES[i] || !t.renameTo(f)) throw new IOException(t("Copie du modèle incomplète", "Incomplete copy of the model"));
        }
    }
    /** Fast cores only: the small ones slow everything down. */
    static int coeurs() {
        List<Long> v = new ArrayList<>(); int n = Runtime.getRuntime().availableProcessors();
        for (int i = 0; i < n; i++) try (BufferedReader r = new BufferedReader(new FileReader("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq"))) { v.add(Long.parseLong(r.readLine().trim())); } catch (IOException | RuntimeException ignore) { }
        if (v.isEmpty()) return Math.max(1, Math.min(4, n / 2)); long m = Collections.max(v); int k = 0; for (long x : v) if (x > m * .8) k++; return Math.max(2, Math.min(k, 4));
    }
    private OrtSession ouvrir(String f, int fils) throws OrtException {
        try (OrtSession.SessionOptions o = new OrtSession.SessionOptions()) { o.setIntraOpNumThreads(fils); o.setMemoryPatternOptimization(true); return env.createSession(new File(dossier, f).getPath(), o); }
    }
    synchronized void preparerTexte() throws Exception {
        if (texte != null) return;
        try (FileChannel c = new FileInputStream(new File(dossier, "mots.bin")).getChannel()) { decoupeur = new Decoupeur(c.map(FileChannel.MapMode.READ_ONLY, 0, c.size())); }
        try (DataInputStream e = new DataInputStream(c.getAssets().open("commun.bin"))) { byte[] b = new byte[commun.length * 4]; e.readFully(b); ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(commun); }
        texte = ouvrir("texte.onnx", coeurs());
    }
    /** The average meaning of common sentences is subtracted: otherwise some images look a bit like everything and show up everywhere. */
    synchronized float[] phrase(String s) throws Exception {
        preparerTexte(); long t = System.nanoTime();
        try (OnnxTensor e = OnnxTensor.createTensor(env, LongBuffer.wrap(decoupeur.decouper(s)), new long[]{1, Decoupeur.LONG}); OrtSession.Result r = texte.run(Collections.singletonMap("input_ids", e), Collections.singleton("pooler_output"))) {
            float[] v = ((float[][]) r.get(0).getValue())[0]; double n = 0; for (float x : v) n += x * x; for (int i = 0; i < v.length; i++) v[i] = v[i] / (float) Math.sqrt(n) - commun[i]; msTexte = (System.nanoTime() - t) / 1000000; return v;
        }
    }
    static final class Vue { short[] vecteur; byte[] couleurs; }
    /** Two ways to run the same model: floats or integers. The faster one depends on the chip, so both are timed once on this phone. */
    volatile String calcul;
    void preparerImage() throws Exception {
        if (image != null) return; android.content.SharedPreferences p = c.getSharedPreferences("calcul", 0); String choix = p.getString("choix", null); calcul = p.getString("mesure", "");
        if ("image4.onnx".equals(choix) || choix == null) try { copierRapide(); } catch (IOException e) { choix = "image.onnx"; }
        if (choix != null) try { image = ouvrir(choix, 1); return; } catch (OrtException e) { android.util.Log.w("FindMeme", "variante", e); image = ouvrir("image.onnx", 1); return; }
        OrtSession a = ouvrir("image.onnx", 1), b = null;
        try {
            b = ouvrir("image4.onnx", 1); float[] x = new float[3 * T * T]; Random g = new Random(1); for (int i = 0; i < x.length; i++) x[i] = g.nextFloat() * 2 - 1; float[] va = passe(a, x), vb = passe(b, x);
            double ab = 0, aa = 0, bb = 0; for (int i = 0; i < va.length; i++) { ab += va[i] * vb[i]; aa += va[i] * va[i]; bb += vb[i] * vb[i]; } boolean pareil = ab / Math.sqrt(aa * bb) > .98;
            long ta = Long.MAX_VALUE, tb = Long.MAX_VALUE; for (int i = 0; i < 3; i++) { long t = System.nanoTime(); passe(a, x); long u = System.nanoTime(); passe(b, x); ta = Math.min(ta, u - t); tb = Math.min(tb, System.nanoTime() - u); }
            boolean rapide = pareil && tb < ta; image = rapide ? b : a; calcul = (rapide ? "entiers" : "décimaux") + ", " + ta / 1000000 + " / " + tb / 1000000 + " ms"; p.edit().putString("choix", rapide ? "image4.onnx" : "image.onnx").putString("mesure", calcul).apply(); (rapide ? a : b).close();
        } catch (OrtException e) { android.util.Log.w("FindMeme", "variante", e); if (b != null) b.close(); image = a; p.edit().putString("choix", "image.onnx").apply(); }
    }
    /** Small file shipped with every update; it uses the weights of image.onnx, already in place. */
    private void copierRapide() throws IOException {
        java.io.ByteArrayOutputStream s = new java.io.ByteArrayOutputStream(); byte[] b = new byte[1 << 16]; try (InputStream e = c.getAssets().open("image4.onnx")) { for (int n; (n = e.read(b)) > 0; ) s.write(b, 0, n); }
        File f = new File(dossier, "image4.onnx"), t = new File(dossier, "image4.onnx.tmp"); if (f.length() == s.size()) return; try (FileOutputStream o = new FileOutputStream(t)) { s.writeTo(o); o.getFD().sync(); } if (!t.renameTo(f)) throw new IOException("Copie incomplète");
    }
    private float[] passe(OrtSession o, float[] x) throws OrtException {
        FloatBuffer f = ByteBuffer.allocateDirect(x.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer(); f.put(x); f.rewind();
        try (OnnxTensor e = OnnxTensor.createTensor(env, f, new long[]{1, 3, T, T}); OrtSession.Result r = o.run(Collections.singletonMap("pixel_values", e), Collections.singleton("pooler_output"))) { return ((float[][]) r.get(0).getValue())[0]; }
    }
    /** Can handle several images at once, after preparerImage. */
    Vue voir(Bitmap b) throws OrtException {
        int l = b.getWidth(), h = b.getHeight(); int[] px = new int[l * h]; b.getPixels(px, 0, l, 0, 0, l, h);
        float[] p = Pixels.reduire(px, l, h, T); Vue v = new Vue(); v.couleurs = Pixels.couleurs(p, T); for (int i = 0; i < p.length; i++) p[i] = p[i] / 127.5f - 1;
        float[] o = passe(image, p); float m = 1e-9f; for (float x : o) m = Math.max(m, Math.abs(x)); v.vecteur = new short[o.length]; for (int i = 0; i < o.length; i++) v.vecteur[i] = (short) Math.round(o[i] / m * 32767); return v;
    }
    /** Frees the image encoder's memory when there is nothing left to analyse. */
    void lacherImage() { if (image != null) try { image.close(); } catch (OrtException ignore) { } image = null; }
}

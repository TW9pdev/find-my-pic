package fr.tw9p.findmeme;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Log;
import com.google.android.gms.tasks.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.*;
import java.util.concurrent.*;

/** Unique dans l'app : tient le modèle, l'index en mémoire et l'analyse des images. */
final class Moteur {
    enum Etat { CHARGE, SANS_MODELE, PRET, PANNE }
    interface Suivi { void change(); }
    private static Moteur seul; static synchronized Moteur de(Context c) { if (seul == null) seul = new Moteur(c.getApplicationContext()); return seul; }

    private final Context c; final Modele modele; final Recherche index = new Recherche(); private final Base base;
    private final ExecutorService prepare = Executors.newSingleThreadExecutor(), cherche = Executors.newSingleThreadExecutor(); private final Handler ui = new Handler(Looper.getMainLooper());
    volatile Etat etat = Etat.CHARGE; volatile String panne = ""; volatile boolean analyse, partiel; volatile int faites, total; volatile long msRecherche;
    private volatile long derniere; private volatile boolean relancer; private int demande; final Set<Suivi> suivis = new CopyOnWriteArraySet<>();

    private Moteur(Context c) {
        this.c = c; modele = new Modele(c); base = new Base(c); mesures = c.getSharedPreferences("calcul", 0); msVoir = mesures.getLong("voir", 0); msLire = mesures.getLong("lire", 0);
        prepare.execute(() -> {
            try {
                base.lire(index::mettre); dire();
                if (!modele.present()) try { modele.installer(c); } catch (java.io.FileNotFoundException e) { etat = Etat.SANS_MODELE; dire(); return; }
                etat = Etat.PRET; dire(); modele.preparerTexte(); modele.phrase("un mème");
            } catch (Throwable e) { Log.e("FindMeme", "démarrage", e); etat = Etat.PANNE; panne = String.valueOf(e.getMessage()); dire(); }
        });
    }
    private void dire() { ui.post(() -> { for (Suivi s : suivis) s.change(); }); }

    // --- Recherche
    interface Reponse { void trouve(List<Recherche.Resultat> r, boolean fini); }
    /** Répond d'abord avec le texte et les couleurs, puis avec le sens de la phrase. Une demande plus récente annule celle-ci. */
    void chercher(String s, int mode, Reponse f) {
        int moi = ++demande; derniere = SystemClock.elapsedRealtime();
        cherche.execute(() -> {
            if (moi != demande) return; long t = System.nanoTime(); List<Recherche.Resultat> a = index.chercher(s, null, mode, 120); if (!a.isEmpty()) ui.post(() -> { if (moi == demande) f.trouve(a, false); });
            if (etat != Etat.PRET) { ui.post(() -> { if (moi == demande) f.trouve(a, true); }); return; }
            try { float[] v = modele.phrase(s); if (moi != demande) return; List<Recherche.Resultat> b = index.chercher(s, v, mode, 120); msRecherche = (System.nanoTime() - t) / 1000000; derniere = SystemClock.elapsedRealtime(); ui.post(() -> { if (moi == demande) f.trouve(b, true); }); }
            catch (Throwable e) { Log.e("FindMeme", "recherche", e); ui.post(() -> { if (moi == demande) f.trouve(a, true); }); }
        });
    }
    void annuler() { demande++; }

    // --- Analyse
    static boolean complet(Context c) { return c.checkSelfPermission(Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED; }
    static boolean autorise(Context c) { return complet(c) || Build.VERSION.SDK_INT >= 34 && c.checkSelfPermission("android.permission.READ_MEDIA_VISUAL_USER_SELECTED") == PackageManager.PERMISSION_GRANTED; }
    static Uri adresse(long id) { return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id); }
    private static final class Image { long id, modif; Bitmap b; Image(long i, long m) { id = i; modif = m; } }

    /** Compare la galerie à l'index puis analyse ce qui manque, les plus récentes d'abord. Sans effet si c'est déjà en cours. */
    synchronized void analyser() {
        if (!autorise(c)) return; if (analyse) { relancer = true; return; } analyse = true; arret = false; relancer = false;
        new Thread(() -> { android.os.Process.setThreadPriority(4); try { do { relancer = false; passer(); } while (relancer && !arret); } catch (Throwable e) { Log.e("FindMeme", "analyse", e); panne = "Analyse interrompue : " + e.getMessage(); } finally { synchronized (this) { analyse = false; } modele.lacherImage(); dire(); } }, "analyse").start();
    }
    private volatile boolean arret; void arreter() { arret = true; } boolean enPause() { return arret && (voit() || lit()); }
    private void passer() throws Exception {
        prepare.submit(() -> { }).get(); if (etat != Etat.PRET) return; partiel = !complet(c);
        Map<Long, Long> vues = base.connues(); List<Image> reste = new ArrayList<>(); Set<Long> la = new HashSet<>();
        try (Cursor q = c.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new String[]{"_id", "date_modified"}, null, null, "date_added DESC")) {
            if (q == null) return; while (q.moveToNext()) { long i = q.getLong(0), m = q.getLong(1); la.add(i); Long v = vues.get(i); if (v == null || v != m) reste.add(new Image(i, m)); }
        }
        // Avec un accès partiel, les images cachées par Android ne sont pas supprimées : elles sont juste retirées des résultats.
        List<Long> parties = new ArrayList<>(); for (long i : vues.keySet()) if (!la.contains(i)) { parties.add(i); index.retirer(i); } if (!partiel) base.oublier(parties);
        // Des images redeviennent visibles (accès élargi) : on les remet. Les illisibles ne sont jamais dans l'index, il ne faut pas les attendre.
        Set<Long> attendues = new HashSet<>(la); attendues.removeAll(base.illisibles()); for (Image i : reste) attendues.remove(i.id);
        if (index.taille() < attendues.size()) base.lire((i, t, v, k) -> { if (la.contains(i)) index.mettre(i, t, v, k); });
        List<Long> textes = base.aLire(); textes.retainAll(la); Set<Long> attente = new HashSet<>(textes); for (Image i : reste) attente.add(i.id);
        aLire.clear(); aLire.addAll(attente); textesTotal = attente.size(); total = la.size(); faites = total - reste.size(); dire(); if (attente.isEmpty()) return;
        PowerManager pm = c.getSystemService(PowerManager.class); PowerManager.WakeLock eveil = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FindMeme:analyse"); eveil.acquire(6 * 3600 * 1000L);
        try { if (!reste.isEmpty()) voir(reste, pm); if (!arret && !relancer) lire(pm); } finally { if (eveil.isHeld()) eveil.release(); }
    }
    /** Premier passage : le modèle voit plusieurs images à la fois, une par cœur rapide. À la fin, toute la galerie se cherche par scène et par couleur. */
    private void voir(List<Image> reste, PowerManager pm) throws Exception {
        modele.preparerImage(); int n = Modele.coeurs(), finies = 0; ExecutorService equipe = Executors.newFixedThreadPool(n), avance = Executors.newSingleThreadExecutor(); long t0 = System.nanoTime();
        try {
            Future<List<Image>> suite = avance.submit(() -> groupe(reste, 0, n));
            for (int k = 0; k < reste.size() && !arret; k += n) {
                List<Image> g = suite.get(); int apres = k + n; suite = apres < reste.size() ? avance.submit(() -> groupe(reste, apres, n)) : null; laisserPasser(pm); if (arret) break;
                List<Future<Modele.Vue>> l = new ArrayList<>(); for (Image i : g) l.add(equipe.submit(() -> { android.os.Process.setThreadPriority(4); return i.b == null ? null : modele.voir(i.b); }));
                // Attendre tout le groupe même en cas de souci : le modèle ne peut être rendu que s'il ne sert plus.
                List<Modele.Vue> v = new ArrayList<>(); ExecutionException souci = null; for (Future<Modele.Vue> f : l) try { v.add(f.get()); } catch (ExecutionException e) { v.add(null); souci = e; } if (souci != null) throw souci;
                for (int q = 0; q < g.size(); q++) {
                    Image i = g.get(q); Modele.Vue w = v.get(q); i.b = null; base.garder(i.id, i.modif, w == null ? null : w.vecteur, w == null ? null : w.couleurs); if (w != null) index.mettre(i.id, "", w.vecteur, w.couleurs); else if (aLire.remove(i.id)) textesTotal--; faites++; finies++;
                }
                msVoir = (System.nanoTime() - t0) / 1000000 / finies; dire();
            }
        } finally { avance.shutdownNow(); equipe.shutdown(); modele.lacherImage(); if (finies >= 20) mesures.edit().putLong("voir", msVoir).apply(); }
    }
    /** Deuxième passage : le texte, en commençant par les images qui en ont sûrement. Jamais en même temps que le premier : ils se disputent
     *  les mêmes cœurs et la lecture devient quatre fois plus lente (mesuré). S'interrompt si de nouvelles images arrivent. */
    private void lire(PowerManager pm) throws Exception {
        List<Long> l = new ArrayList<>(aLire); float[] sens = new float[Recherche.DIM]; for (String s : new String[]{"une image avec du texte écrit dessus", "une phrase écrite", "un mème avec une légende"}) { float[] v = modele.phrase(s); for (int k = 0; k < sens.length; k++) sens[k] += v[k]; } index.ranger(l, sens);
        ExecutorService avance = Executors.newSingleThreadExecutor(); TextRecognizer lecteur = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS); long t0 = System.nanoTime(); int finies = 0;
        try {
            Future<Bitmap> suite = null;
            for (int k = 0; k < l.size() && !arret && !relancer; k++) {
                long id = l.get(k); Bitmap b = suite == null ? ouvrir(id, 750000) : suite.get(); long apres = k + 1 < l.size() ? l.get(k + 1) : -1; suite = apres < 0 ? null : avance.submit(() -> ouvrir(apres, 750000)); laisserPasser(pm); if (arret) break; String texte = "";
                if (b != null && b.getWidth() >= 32 && b.getHeight() >= 32) try { texte = Tasks.await(lecteur.process(InputImage.fromBitmap(b, 0)), 20, TimeUnit.SECONDS).getText(); } catch (ExecutionException | TimeoutException e) { Log.w("FindMeme", "texte illisible", e); }
                base.ecrire(id, texte); index.ecrire(id, texte); aLire.remove(id); finies++; msLire = (System.nanoTime() - t0) / 1000000 / finies; if (finies % 5 == 0 || aLire.isEmpty()) dire();
            }
        } finally { avance.shutdownNow(); lecteur.close(); if (finies >= 20) mesures.edit().putLong("lire", msLire).apply(); }
    }
    /** Images dont le texte n'est pas encore lu. */
    final Set<Long> aLire = ConcurrentHashMap.newKeySet(); volatile int textesTotal; volatile long msVoir, msLire; private final SharedPreferences mesures;
    boolean voit() { return total > 0 && faites < total; }
    boolean lit() { return !voit() && !aLire.isEmpty(); }
    /** Une recherche passe toujours avant l'analyse ; un téléphone trop chaud fait une pause. */
    private void laisserPasser(PowerManager pm) throws InterruptedException {
        while (SystemClock.elapsedRealtime() - derniere < 1200 && derniere > 0 && !arret) Thread.sleep(150);
        while (pm.getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_SEVERE && !arret) Thread.sleep(5000);
    }
    private List<Image> groupe(List<Image> l, int k, int n) { List<Image> g = new ArrayList<>(l.subList(k, Math.min(k + n, l.size()))); for (Image i : g) i.b = ouvrir(i.id, 300000); return g; }
    private Bitmap ouvrir(long id, int surface) { try { return lire(c, id, 1280, surface); } catch (Throwable e) { Log.w("FindMeme", "image illisible " + id + " : " + e); return null; } }
    /** Première image pour un GIF, sens de l'appareil photo respecté, plus grand côté limité. */
    static Bitmap lire(Context c, long id, int max) throws java.io.IOException { return lire(c, id, max, Integer.MAX_VALUE); }
    /** La lecture du texte coûte selon la surface : la limiter garde nettes les captures d'écran tout en hauteur, là où le texte est petit. */
    private static Bitmap lire(Context c, long id, int max, int surface) throws java.io.IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), adresse(id)), (d, info, s) -> {
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); int l = info.getSize().getWidth(), h = info.getSize().getHeight(); float e = (float) Math.min((double) max / Math.max(l, h), Math.sqrt((double) surface / ((double) l * h)));
            if (e < 1) d.setTargetSize(Math.max(1, Math.round(l * e)), Math.max(1, Math.round(h * e)));
        });
    }
}

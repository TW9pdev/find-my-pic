package fr.tw9p.findmeme;

import static fr.tw9p.findmeme.Langue.t;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.*;
import android.util.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** The interface: every result says why it is there. */
public final class MainActivity extends Activity implements Moteur.Suivi {
    static final int FOND = 0xff211915, CARTE = 0xff362a24, TRAIT = 0xff3d2f28, ENCRE = 0xfffbeee6, DOUX = 0xffd3b6a6, VIF = 0xffff8a4f, SUR = 0xff2a1206, PECHE = 0xffffc7a6;
    /** One row of the list; `r` is null for recent images. */
    private static final class Ligne { final long id, date; final Recherche.Resultat r; Ligne(long i, long d, Recherche.Resultat r) { id = i; date = d; this.r = r; } }
    private Moteur m; private FrameLayout racine; private LinearLayout accueil; private View page; private String nomPage = ""; private EditText champ; private TextView etat, vide; private final TextView[] puces = new TextView[4]; private ListView liste; private FrameLayout carteHaut; private Supplement plus;
    private boolean analysePassee; private int mode, vuTaille = -1; private String montre; private List<Ligne> lignes = new ArrayList<>(); private final List<Runnable> maj = new ArrayList<>();
    private final ExecutorService vignettes = Executors.newFixedThreadPool(4); final Handler ui = new Handler(Looper.getMainLooper());
    private final LruCache<Long, Bitmap> cache = new LruCache<>(48 << 20) { @Override protected int sizeOf(Long k, Bitmap b) { return b.getByteCount(); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); m = Moteur.de(this); plus = new Supplement(this); racine = new FrameLayout(this); racine.setBackgroundColor(FOND); setContentView(racine); String[] filtres = {t("Tout", "All"), t("Texte", "Text"), t("Scène", "Scene"), t("Couleur", "Colour")};
        racine.setOnApplyWindowInsetsListener((v, i) -> { if (Build.VERSION.SDK_INT >= 30) { Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime()); v.setPadding(s.left, s.top, s.right, s.bottom); } else v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; });
        accueil = colonne(); racine.addView(accueil); LinearLayout h = new LinearLayout(this); h.setGravity(Gravity.CENTER_VERTICAL); accueil.addView(h, marges(-1, -2, 14, 12, 14, 0));
        champ = new EditText(this); champ.setHint(t("Décris une image", "Describe a picture")); champ.setTextColor(ENCRE); champ.setHintTextColor(DOUX); champ.setTextSize(17); champ.setSingleLine(); champ.setFilters(new InputFilter[]{new InputFilter.LengthFilter(300)}); champ.setImeOptions(EditorInfo.IME_ACTION_SEARCH); champ.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); champ.setBackground(rond(CARTE, 14)); champ.setPadding(dp(16), dp(14), dp(44), dp(14));
        FrameLayout z = new FrameLayout(this); z.addView(champ, new FrameLayout.LayoutParams(-1, -2)); ImageView x = icone(R.drawable.croix, t("Effacer", "Clear"), v -> champ.setText("")); x.setVisibility(View.GONE); z.addView(x, new FrameLayout.LayoutParams(dp(48), -1, Gravity.END)); h.addView(z, new LinearLayout.LayoutParams(0, -2, 1)); h.addView(icone(R.drawable.reglages, t("Réglages", "Settings"), v -> reglages()), marges(48, 48, 4, 0, 0, 0));
        champ.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence s, int a, int d, int e) { } public void onTextChanged(CharSequence s, int a, int d, int e) { } public void afterTextChanged(Editable s) { x.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE); ui.removeCallbacks(chercher); ui.postDelayed(chercher, 120); } });
        champ.setOnEditorActionListener((v, a, e) -> { clavier(false); return true; });
        LinearLayout f = new LinearLayout(this); accueil.addView(f, marges(-1, -2, 14, 6, 14, 0));
        for (int i = 0; i < 4; i++) { int k = i; TextView t = texte(filtres[i], 15, DOUX, false); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(48)); t.setOnClickListener(v -> { mode = k; filtres(); if (champ.length() > 0) { montre = null; chercher.run(); } }); puces[i] = t; f.addView(t, new LinearLayout.LayoutParams(-2, -2)); }
        carteHaut = new FrameLayout(this); accueil.addView(carteHaut, marges(-1, -2, 14, 0, 14, 0));
        etat = texte("", 14, DOUX, false); etat.setGravity(Gravity.CENTER_VERTICAL); etat.setMinHeight(dp(44)); etat.setPadding(dp(16), 0, dp(16), 0); etat.setOnClickListener(v -> { if (!Moteur.autorise(this)) ouvrirDroits(); else if (m.partiel) demander(); else if (enCours()) analyse(); }); accueil.addView(etat);
        FrameLayout bas = new FrameLayout(this); accueil.addView(bas, new LinearLayout.LayoutParams(-1, 0, 1)); liste = new ListView(this); liste.setDivider(null); liste.setClipToPadding(false); liste.setPadding(0, 0, 0, dp(12)); liste.setAdapter(new Images()); liste.setOnItemClickListener((g, v, i, id) -> { if (i < lignes.size()) image(lignes.get(i)); }); bas.addView(liste);
        liste.setOnScrollListener(new AbsListView.OnScrollListener() { public void onScrollStateChanged(AbsListView v, int s) { if (s == SCROLL_STATE_TOUCH_SCROLL) clavier(false); } public void onScroll(AbsListView v, int a, int c, int d) { } });
        vide = texte("", 17, DOUX, false); vide.setGravity(Gravity.CENTER); vide.setPadding(dp(30), dp(40), dp(30), 0); bas.addView(vide, new FrameLayout.LayoutParams(-1, -2));
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::reculer); filtres(); recentes(); if (b != null && b.getBoolean("reglages")) reglages();
    }
    /** Only used when the language changes: come back to the settings. */
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean("reglages", nomPage.equals("reglages")); }
    private void reculer() { if (page != null) { if (nomPage.equals("apropos")) { reglages(); return; } if (nomPage.equals("mentions")) { apropos(); return; } if (nomPage.equals("analyse")) analysePassee = true; fermer(); } else if (champ.length() > 0) champ.setText(""); else moveTaskToBack(true); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { reculer(); }
    @Override protected void onStart() { super.onStart(); m.suivis.add(this); if (Moteur.autorise(this)) demarrer(); else demander(); change(); plus.demarrer(); }
    @Override protected void onStop() { super.onStop(); m.suivis.remove(this); }
    @Override protected void onDestroy() { super.onDestroy(); vignettes.shutdownNow(); }
    private void demarrer() { if (!m.enPause()) ServiceAnalyse.lancer(this); Veille.poser(this); recentes(); }
    private void demander() {
        List<String> l = new ArrayList<>(); if (Build.VERSION.SDK_INT >= 33) { l.add("android.permission.READ_MEDIA_IMAGES"); l.add("android.permission.POST_NOTIFICATIONS"); } else l.add("android.permission.READ_EXTERNAL_STORAGE"); if (Build.VERSION.SDK_INT >= 34) l.add("android.permission.READ_MEDIA_VISUAL_USER_SELECTED"); requestPermissions(l.toArray(new String[0]), 1);
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) { if (Moteur.autorise(this)) demarrer(); change(); }
    private void ouvrirDroits() { lancer(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }

    // --- Search
    private boolean enCours() { return m.voit() || m.lit(); }
    private int textesLus() { return m.textesTotal - m.aLire.size(); }
    @Override public void change() {
        String s = !Moteur.autorise(this) ? t("Accès aux images refusé. Touche ici pour l’autoriser.", "No access to your pictures. Tap here to allow it.") : m.etat == Moteur.Etat.CHARGE ? t("Préparation…", "Getting ready…") : m.etat == Moteur.Etat.SANS_MODELE ? t("Modèle absent : installe l’APK complet de Find My Pic.", "Model missing: install the full Find My Pic APK.") : m.etat == Moteur.Etat.PANNE ? t("Panne : ", "Error: ") + m.panne
            : m.voit() ? nombre(m.faites) + t(" images vues sur ", " pictures seen out of ") + nombre(m.total) + (m.enPause() ? t(", en pause", ", paused") : "") : m.lit() ? t("Textes lus : ", "Texts read: ") + nombre(textesLus()) + t(" sur ", " out of ") + nombre(m.textesTotal) + (m.enPause() ? t(", en pause", ", paused") : "") : m.partiel ? t("Accès à une partie des images. Touche ici pour tout autoriser.", "Access to some pictures only. Tap here to allow all.") : ""; mettre(etat, s); etat.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE);
        // The first analysis opens full screen, unless the user already left it.
        if (page == null && !analysePassee && champ.length() == 0 && m.etat == Moteur.Etat.PRET && m.total - m.faites > 60 && m.faites < m.total / 2) analyse();
        for (Runnable r : new ArrayList<>(maj)) r.run(); if (champ.length() > 0 && vuTaille >= 0 && m.index.taille() - vuTaille >= 25) chercher.run();
    }
    private void filtres() { for (int i = 0; i < 4; i++) { boolean o = i == mode; puces[i].setTextColor(o ? SUR : PECHE); puces[i].setSelected(o); puces[i].setPadding(dp(14), 0, dp(14), 0); android.graphics.drawable.InsetDrawable d = new android.graphics.drawable.InsetDrawable(rond(o ? VIF : CARTE, 10), 0, dp(6), dp(6), dp(6)); puces[i].setBackground(d); puces[i].setPadding(dp(14), 0, dp(20), 0); puces[i].setMinHeight(dp(48)); } }
    private final Runnable chercher = this::lancerRecherche;
    private void lancerRecherche() {
        String q = champ.getText().toString().trim(); if (q.isEmpty()) { m.annuler(); vuTaille = -1; recentes(); return; } if (mode == Recherche.COULEUR && !Recherche.aCouleur(q)) { m.annuler(); montre = null; montrer(new ArrayList<>(), true, t("Ajoute une couleur à ta phrase, par exemple « jaune ».", "Add a colour to your description, for example “yellow”.")); return; }
        vuTaille = m.index.taille(); boolean neuf = !q.equals(montre); montre = q; m.chercher(q, mode, (r, fini) -> { List<Ligne> l = new ArrayList<>(); for (Recherche.Resultat x : r) l.add(new Ligne(x.id, 0, x)); if (!l.isEmpty() || fini) montrer(l, neuf, mode == Recherche.TEXTE ? m.voit() || m.lit() ? t("Aucune image lue ne contient ces mots pour l’instant.", "No picture read so far contains these words.") : t("Aucune image ne contient ces mots.", "No picture contains these words.") : t("Rien trouvé.", "Nothing found.")); });
    }
    private void recentes() {
        if (!Moteur.autorise(this) || champ.length() > 0) return; montre = null;
        vignettes.execute(() -> { List<Ligne> l = new ArrayList<>(); try (android.database.Cursor q = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new String[]{"_id", "date_added"}, null, null, "date_added DESC")) { while (q != null && q.moveToNext()) l.add(new Ligne(q.getLong(0), q.getLong(1) * 1000, null)); } ui.post(() -> { if (champ.length() == 0) montrer(l, false, t("Aucune image dans la galerie.", "No pictures in the gallery.")); }); });
    }
    private void montrer(List<Ligne> l, boolean haut, String rien) { lignes = l; ((BaseAdapter) liste.getAdapter()).notifyDataSetChanged(); if (haut) liste.setSelection(0); mettre(vide, l.isEmpty() ? rien : ""); }
    /** What really counted for this result. */
    static String raison(Recherche.Resultat r) {
        List<String> l = new ArrayList<>(); if (r.scene >= .3f) l.add(t("scène", "scene")); if (r.lu >= .3f) l.add(t("texte", "text")); if (r.teinte > 0) l.add(Recherche.nomTeinte(r.couleur, Langue.en)); if (l.isEmpty()) return t("Ressemblance faible", "Weak match");
        String s = l.size() == 1 ? l.get(0) : String.join(", ", l.subList(0, l.size() - 1)) + t(" et ", " and ") + l.get(l.size() - 1); return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
    private String lu(long id) { return m.index.texte(id).replaceAll("\\s+", " ").trim(); }
    private static final class Vue { ImageView i; TextView a, b; }
    private final class Images extends BaseAdapter {
        public int getCount() { return lignes.size(); } public Object getItem(int i) { return i < lignes.size() ? lignes.get(i) : null; }
        /** The list may still ask for a row that has just disappeared. */
        public long getItemId(int i) { return i >= 0 && i < lignes.size() ? lignes.get(i).id : -1; } @Override public boolean hasStableIds() { return true; }
        public View getView(int i, View v, ViewGroup g) {
            Vue w; if (v == null) {
                w = new Vue(); LinearLayout l = new LinearLayout(MainActivity.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(14), dp(6), dp(14), dp(6)); w.i = new ImageView(MainActivity.this); w.i.setScaleType(ImageView.ScaleType.CENTER_CROP); w.i.setBackground(rond(CARTE, 10)); w.i.setClipToOutline(true); l.addView(w.i, new LinearLayout.LayoutParams(dp(88), dp(80)));
                LinearLayout c = colonne(); l.addView(c, marges(0, -2, 13, 0, 0, 0)); ((LinearLayout.LayoutParams) c.getLayoutParams()).weight = 1; w.a = texte("", 16, ENCRE, true); c.addView(w.a); w.b = texte("", 14, DOUX, false); w.b.setMaxLines(2); w.b.setEllipsize(TextUtils.TruncateAt.END); c.addView(w.b); l.setTag(w); v = l;
            } else w = (Vue) v.getTag();
            Ligne x = lignes.get(i); String t = lu(x.id); w.a.setText(x.r == null ? Langue.jour(x.date) : raison(x.r)); w.b.setText(t.isEmpty() ? !m.index.contient(x.id) ? t("Pas encore analysée", "Not analysed yet") : m.aLire.contains(x.id) ? t("Texte pas encore lu", "Text not read yet") : t("Aucun texte lu", "No text found") : Langue.cite(t)); vignette(w.i, x.id); return v;
        }
    }
    private void vignette(ImageView w, long id) {
        w.setTag(id); Bitmap b = cache.get(id); w.setImageBitmap(b); if (b != null) return;
        vignettes.execute(() -> { if (!Long.valueOf(id).equals(w.getTag())) return; try { if (Moteur.demesuree(this, id)) return; Bitmap n = getContentResolver().loadThumbnail(Moteur.adresse(id), new Size(320, 320), null); cache.put(id, n); ui.post(() -> { if (Long.valueOf(id).equals(w.getTag())) w.setImageBitmap(n); }); } catch (java.io.IOException | RuntimeException ignore) { } });
    }

    // --- Pages
    private LinearLayout page(String nom, String titre) { fermer(); clavier(false); nomPage = nom; LinearLayout c = colonne(); c.setBackgroundColor(FOND); c.setClickable(true); c.setPadding(dp(16), dp(12), dp(16), dp(16)); racine.addView(page = c); accueil.setVisibility(View.INVISIBLE); if (titre != null) { TextView t = texte(titre, 27, ENCRE, true); if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true); c.addView(t, marges(-1, -2, 0, 12, 0, 12)); } return c; }
    /** For Supplement's cards. */
    void rafraichir() { plus.carte(carteHaut); for (Runnable r : new ArrayList<>(maj)) r.run(); }
    void refaireReglages() { if (nomPage.equals("reglages")) reglages(); }
    private void fermer() { maj.clear(); if (page != null) racine.removeView(page); page = null; nomPage = ""; accueil.setVisibility(View.VISIBLE); }
    private LinearLayout rangee(LinearLayout c, String nom) { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setMinimumHeight(dp(46)); l.addView(texte(nom, 16, ENCRE, false), new LinearLayout.LayoutParams(0, -2, 1)); c.addView(l); View t = new View(this); t.setBackgroundColor(TRAIT); c.addView(t, new LinearLayout.LayoutParams(-1, dp(1))); return l; }
    private void mesure(LinearLayout c, String nom, float v) { LinearLayout l = rangee(c, nom); Barre b = new Barre(this); b.mettre(v); l.addView(b, new LinearLayout.LayoutParams(dp(180), dp(8))); l.setContentDescription(nom + " : " + Math.round(v * 100) + " %"); }
    private TextView valeur(LinearLayout c, String nom, String v) { TextView t = texte(v, 16, PECHE, false); rangee(c, nom).addView(t); return t; }
    LinearLayout boutons(LinearLayout c, View... v) { LinearLayout l = new LinearLayout(this); for (int i = 0; i < v.length; i++) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, i == 0 ? 1.4f : 1); if (i > 0) p.setMarginStart(dp(8)); l.addView(v[i], p); } c.addView(l, marges(-1, -2, 0, 14, 0, 0)); return l; }
    private void image(Ligne x) {
        LinearLayout c = page("image", null); c.setPadding(dp(16), dp(12), dp(16), dp(16)); ImageView w = new ImageView(this); w.setImageBitmap(cache.get(x.id)); w.setContentDescription(t("Image ouverte", "Opened picture")); c.addView(w, new LinearLayout.LayoutParams(-1, 0, 1)); View moi = c;
        vignettes.execute(() -> { try { Bitmap b = Moteur.lire(this, x.id, 2048); ui.post(() -> { if (page == moi) w.setImageBitmap(b); }); } catch (Throwable e) { Log.w("FindMeme", "image", e); } });
        if (x.r != null) { c.addView(texte(t("Pourquoi elle sort", "Why it shows up"), 22, ENCRE, true), marges(-1, -2, 0, 14, 0, 2)); mesure(c, t("Scène", "Scene"), x.r.scene); mesure(c, t("Texte", "Text"), x.r.lu); if (x.r.couleur >= 0) mesure(c, t("Couleur : ", "Colour: ") + Recherche.nomTeinte(x.r.couleur, Langue.en), x.r.teinte); }
        String s = lu(x.id); if (!s.isEmpty()) { TextView t = texte(Langue.cite(s), 15, DOUX, false); t.setMaxLines(4); t.setEllipsize(TextUtils.TruncateAt.END); t.setTextIsSelectable(true); c.addView(t, marges(-1, -2, 0, 12, 0, 0)); }
        Uri u = Moteur.adresse(x.id); String type = getContentResolver().getType(u);
        boutons(c, bouton(t("Partager", "Share"), true, v -> lancer(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))), bouton(t("Ouvrir", "Open"), false, v -> lancer(new Intent(Intent.ACTION_VIEW).setDataAndType(u, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))));
    }
    /** Two stages, two pages: the first closes by itself once the whole gallery is searchable. */
    private void analyse() {
        boolean voit = m.voit(); LinearLayout c = page("analyse", null), h = new LinearLayout(this); h.setGravity(Gravity.CENTER_VERTICAL); TextView n = texte(voit ? t("J’apprends ta galerie", "Learning your gallery") : t("Je lis les textes", "Reading the texts"), 27, ENCRE, true); if (Build.VERSION.SDK_INT >= 28) n.setAccessibilityHeading(true); h.addView(n, new LinearLayout.LayoutParams(0, -2, 1)); h.addView(icone(R.drawable.reglages, t("Réglages", "Settings"), v -> reglages()), new LinearLayout.LayoutParams(dp(48), dp(48))); c.addView(h, marges(-1, -2, 0, 8, 0, 8));
        FrameLayout f = new FrameLayout(this); c.addView(f); maj.add(() -> plus.carte(f)); TextView a = valeur(c, voit ? t("Images vues", "Pictures seen") : t("Textes lus", "Texts read"), ""), d = valeur(c, voit ? t("Recherche prête dans", "Search ready in") : t("Temps restant", "Time left"), ""); Barre p = new Barre(this); c.addView(p, marges(-1, 8, 0, 18, 0, 14));
        c.addView(texte(voit ? t("Laisse cette page ouverte et branche le téléphone : l’écran reste allumé et ça va plus vite. Les textes écrits sur les images seront lus juste après, pendant que tu cherches.", "Keep this page open and plug the phone in: the screen stays on and it goes faster. The text written on your pictures is read right after, while you search.") : t("Toute ta galerie se cherche déjà par scène et par couleur. Les images qui ont sûrement du texte passent en premier.", "Your whole gallery can already be searched by scene and colour. Pictures that most likely contain text go first."), 15, DOUX, false)); c.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        Button z = bouton("Pause", false, v -> { if (m.enPause()) ServiceAnalyse.lancer(this); else m.arreter(); ui.postDelayed(this::change, 150); }); boutons(c, bouton(voit ? t("Chercher quand même", "Search anyway") : t("Chercher", "Search"), true, v -> { analysePassee = true; fermer(); }), z);
        maj.add(() -> { if (m.voit() != voit || !enCours()) { fermer(); return; } int fait = voit ? m.faites : textesLus(), tout = voit ? m.total : m.textesTotal; mettre(a, nombre(fait) + " / " + nombre(tout)); mettre(d, m.enPause() ? t("en pause", "paused") : reste(voit ? m.msVoir : m.msLire, tout - fait)); p.mettre((float) fait / Math.max(1, tout)); mettre(z, m.enPause() ? t("Reprendre", "Resume") : "Pause"); c.setKeepScreenOn(!m.enPause()); }); for (Runnable r : new ArrayList<>(maj)) r.run();
    }
    private static String reste(long ms, int n) { long s = ms * n / 1000; return ms == 0 ? t("calcul…", "calculating…") : s < 90 ? t("moins de 2 min", "less than 2 min") : s < 5400 ? t("environ ", "about ") + (s + 30) / 60 + " min" : t("environ ", "about ") + s / 3600 + " h " + String.format(Locale.ROOT, "%02d", s % 3600 / 60); }
    private void reglages() {
        LinearLayout c = page("reglages", t("Réglages", "Settings")); FrameLayout f = new FrameLayout(this); c.addView(f); maj.add(() -> plus.carte(f)); LinearLayout g = rangee(c, t("Langue", "Language")); for (boolean anglais : new boolean[]{false, true}) { boolean ici = anglais == Langue.en; Button o = bouton(anglais ? "English" : "Français", ici, v -> { if (!ici) { Langue.choisir(this, anglais); recreate(); } }); o.setSelected(ici); g.addView(o, marges(-2, -2, 6, 6, 0, 6)); }
        valeur(c, t("Version installée", "Installed version"), BuildConfig.VERSION_NAME); TextView a = valeur(c, t("Images vues", "Pictures seen"), ""), x = valeur(c, t("Textes lus", "Texts read"), ""), p = valeur(c, t("Place utilisée", "Space used"), "…"), t = valeur(c, t("Dernière recherche", "Last search"), ""), i = valeur(c, t("Voir une image", "Seeing a picture"), ""), e = valeur(c, t("Lire son texte", "Reading its text"), ""), k = valeur(c, t("Calcul", "Computation"), "");
        maj.add(() -> { mettre(a, nombre(m.index.taille())); mettre(x, m.lit() || m.voit() ? nombre(textesLus()) + " / " + nombre(m.textesTotal) : t("tous", "all")); mettre(t, m.msRecherche == 0 ? t("pas encore", "not yet") : m.msRecherche + " ms"); mettre(i, m.msVoir == 0 ? t("pas encore", "not yet") : m.msVoir + " ms"); mettre(k, m.modele.calcul.isEmpty() ? t("pas encore mesuré", "not measured yet") : Langue.en ? m.modele.calcul.replace("entiers", "integers").replace("décimaux", "floats") : m.modele.calcul); mettre(e, m.msLire == 0 ? t("pas encore", "not yet") : m.msLire + " ms"); }); for (Runnable r : new ArrayList<>(maj)) r.run();
        View moi = c; vignettes.execute(() -> { long o = poids(getNoBackupFilesDir()); ui.post(() -> { if (page == moi) mettre(p, nombre((int) (o / 1000000)) + t(" Mo", " MB")); }); });
        c.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1)); plus.pied(c); boutons(c, bouton(t("À propos et licences", "About and licences"), false, v -> apropos()));
    }
    private static long poids(java.io.File f) { if (f.isFile()) return f.length(); long s = 0; java.io.File[] l = f.listFiles(); if (l != null) for (java.io.File x : l) s += poids(x); return s; }

    /** Component licences, and what the app does with the images. */
    private void apropos() {
        LinearLayout c = page("apropos", t("À propos", "About")), d = colonne(); ScrollView v = new ScrollView(this); v.addView(d); c.addView(v, new LinearLayout.LayoutParams(-1, 0, 1)); StringBuilder t = new StringBuilder();
        d.addView(texte(getString(Langue.en ? R.string.confidentialite_en : R.string.confidentialite), 15, ENCRE, false), marges(-1, -2, 0, 0, 0, 18));
        try (java.io.BufferedReader e = new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open(t("licences.txt", "licences-en.txt")), java.nio.charset.StandardCharsets.UTF_8))) { for (String l; (l = e.readLine()) != null; ) t.append(l).append('\n'); } catch (java.io.IOException e) { Log.w("FindMeme", "licences", e); }
        d.addView(texte(t.toString(), 13, DOUX, false)); boutons(c, bouton(t("Mentions des composants", "Component notices"), false, x -> mentions()));
    }
    /** Notices of everything ONNX Runtime and ML Kit contain: long, so shown as a list of blocks. */
    private void mentions() {
        LinearLayout c = page("mentions", t("Mentions", "Notices")); ListView v = new ListView(this); v.setDivider(null); c.addView(v, new LinearLayout.LayoutParams(-1, 0, 1)); View moi = c;
        vignettes.execute(() -> { List<String> l = new ArrayList<>(); try (java.io.BufferedReader e = new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open("mentions.txt"), java.nio.charset.StandardCharsets.UTF_8))) { StringBuilder s = new StringBuilder(); int n = 0; for (String x; (x = e.readLine()) != null; ) { s.append(x).append('\n'); if (++n % 40 == 0) { l.add(s.toString()); s.setLength(0); } } l.add(s.toString()); } catch (java.io.IOException e) { Log.w("FindMeme", "mentions", e); }
            ui.post(() -> { if (page == moi) v.setAdapter(new ArrayAdapter<String>(this, 0, l) { @Override public View getView(int i, View w, ViewGroup g) { TextView x = w == null ? texte("", 12, DOUX, false) : (TextView) w; x.setText(getItem(i)); return x; } @Override public boolean isEnabled(int i) { return false; } }); }); });
    }

    // --- Small helpers
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private static String nombre(int n) { return java.text.NumberFormat.getInstance(Langue.locale()).format(n); }
    private static void mettre(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }
    private void clavier(boolean oui) { getSystemService(InputMethodManager.class).hideSoftInputFromWindow(champ.getWindowToken(), 0); champ.clearFocus(); }
    void lancer(Intent i) { try { startActivity(i); } catch (ActivityNotFoundException e) { dire(t("Aucune application pour ça.", "No app can do that.")); } }
    void dire(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    LinearLayout colonne() { LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); return c; }
    LinearLayout.LayoutParams marges(int l, int h, int g, int t, int d, int b) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(l > 0 ? dp(l) : l, h > 0 ? dp(h) : h); p.setMargins(dp(g), dp(t), dp(d), dp(b)); return p; }
    TextView texte(String s, int t, int c, boolean gras) { TextView v = new TextView(this); v.setText(s); v.setTextSize(t); v.setTextColor(c); if (gras) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return v; }
    GradientDrawable rond(int c, int r) { GradientDrawable d = new GradientDrawable(); d.setColor(c); d.setCornerRadius(dp(r)); return d; }
    Button bouton(String s, boolean fort, View.OnClickListener a) { Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(16); b.setTextColor(fort ? SUR : ENCRE); b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33000000), rond(fort ? VIF : CARTE, 12), null)); b.setMinHeight(dp(50)); b.setStateListAnimator(null); b.setOnClickListener(a); return b; }
    private ImageView icone(int r, String nom, View.OnClickListener a) { ImageView v = new ImageView(this); v.setImageResource(r); v.setScaleType(ImageView.ScaleType.CENTER); v.setContentDescription(nom); v.setOnClickListener(a); return v; }
    private static final class Barre extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private float v; Barre(Context c) { super(c); }
        void mettre(float x) { v = x; invalidate(); }
        @Override protected void onDraw(Canvas c) { float h = getHeight(), l = getWidth(); p.setColor(TRAIT); c.drawRoundRect(0, 0, l, h, h / 2, h / 2, p); if (v > 0) { p.setColor(VIF); c.drawRoundRect(0, 0, Math.max(h, l * Math.min(1, v)), h, h / 2, h / 2, p); } }
    }
}

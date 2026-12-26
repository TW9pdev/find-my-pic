package fr.tw9p.findmeme;

import java.text.Normalizer;
import java.util.*;

/** The whole analysed gallery, in memory: a search scans everything in milliseconds, without touching the disk. */
final class Recherche {
    static final int DIM = 768;
    static final int TOUT = 0, TEXTE = 1, SCENE = 2, COULEUR = 3;
    /** `scene`, `lu` (text) and `teinte` (colour): what counted, from 0 to 1. `couleur`: index of the requested colour, or -1. */
    static final class Resultat { final long id; final float note, scene, lu, teinte; final int couleur; Resultat(long i, float n, float s, float l, float t, int c) { id = i; note = n; scene = s; lu = l; teinte = t; couleur = c; } }

    private long[] ids = new long[1024]; private short[] vec = new short[1024 * DIM]; private float[] norme = new float[1024]; private byte[][] coul = new byte[1024][]; private String[] texte = new String[1024];
    private final Map<Long, Integer> place = new HashMap<>(); private final Map<String, BitSet> mots = new HashMap<>(); private int n;

    synchronized int taille() { return n; }
    synchronized boolean contient(long id) { return place.containsKey(id); }
    static boolean aCouleur(String phrase) { for (String m : mots(phrase)) if (teinte(m) >= 0) return true; return false; }
    synchronized String texte(long id) { Integer i = place.get(id); return i == null ? "" : texte[i]; }

    synchronized void mettre(long id, String t, short[] v, byte[] c) {
        retirer(id); if (v.length != DIM) return;
        if (n == ids.length) { int k = n * 2; ids = Arrays.copyOf(ids, k); vec = Arrays.copyOf(vec, k * DIM); norme = Arrays.copyOf(norme, k); coul = Arrays.copyOf(coul, k); texte = Arrays.copyOf(texte, k); }
        System.arraycopy(v, 0, vec, n * DIM, DIM); double s = 0; for (short x : v) s += (double) x * x; norme[n] = s == 0 ? 0 : (float) (1 / Math.sqrt(s));
        ids[n] = id; coul[n] = c; texte[n] = t; place.put(id, n); marquer(n, true); n++;
    }
    /** The text comes after the image, in the second pass. */
    synchronized void ecrire(long id, String t) { Integer i = place.get(id); if (i == null) return; marquer(i, false); texte[i] = t; marquer(i, true); }
    /** Images closest to a meaning first; those not in the index last. */
    synchronized void ranger(List<Long> l, float[] sens) {
        Map<Long, Float> z = new HashMap<>(); for (long id : l) { Integer i = place.get(id); float d = 0; if (i != null) for (int k = 0; k < DIM; k++) d += vec[i * DIM + k] * sens[k]; z.put(id, i == null ? -9 : d * norme[i]); }
        l.sort((a, b) -> Float.compare(z.get(b), z.get(a)));
    }
    /** The last image takes the freed slot. */
    synchronized void retirer(long id) {
        Integer o = place.remove(id); if (o == null) return; int i = o, d = --n; marquer(i, false);
        if (i != d) { marquer(d, false); System.arraycopy(vec, d * DIM, vec, i * DIM, DIM); norme[i] = norme[d]; ids[i] = ids[d]; coul[i] = coul[d]; texte[i] = texte[d]; place.put(ids[i], i); marquer(i, true); }
        coul[d] = null; texte[d] = null;
    }
    private void marquer(int i, boolean oui) { for (String m : mots(texte[i])) { BitSet b = mots.get(m); if (oui) { if (b == null) mots.put(m, b = new BitSet()); b.set(i); } else if (b != null) { b.clear(i); if (b.isEmpty()) mots.remove(m); } } }

    /** No accents or punctuation, lower case. */
    static String simple(String s) { return Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace("œ", "oe").replace("æ", "ae"), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replaceAll("[^\\p{L}\\p{N}]+", " ").trim(); }
    static List<String> mots(String s) { String t = simple(s); return t.isEmpty() ? Collections.emptyList() : Arrays.asList(t.split(" ")); }
    private static final Set<String> VIDES = new HashSet<>(Arrays.asList(("a au aux avec ce ces cette d dans de des du elle en est et il ils j je l la le les leur m ma mes mon n ne on ou par pas pour qu que qui s sa se ses son sont sur t ta te tes ton tu un une "
        + "image photo meme memes ecrit texte fond couleur the of and is an in at to with my it its this that for from by are picture pic written text background color colour").split(" ")));
    private static final String[] TEINTES = {"rouge red", "orange", "jaune yellow", "vert verte green", "bleu bleue blue", "violet violette mauve purple", "rose pink", "marron brun brune brown", "noir noire black", "blanc blanche white", "gris grise grey gray"};
    private static final String[] COLOURS = {"red", "orange", "yellow", "green", "blue", "purple", "pink", "brown", "black", "white", "grey"};
    static String nomTeinte(int i, boolean en) { return en ? COLOURS[i] : Pixels.COULEURS[i]; }
    static int teinte(String m) { for (int i = 0; i < TEINTES.length; i++) for (String t : TEINTES[i].split(" ")) if (m.equals(t) || m.equals(t + "s")) return i; return -1; }

    /** `scene`: the meaning of the sentence according to the model, or null if not computed yet (only text and colours count then). */
    synchronized List<Resultat> chercher(String phrase, float[] scene, int mode, int max) {
        List<Resultat> r = new ArrayList<>(); if (n == 0) return r; float[] z = new float[n], note = new float[n], part = new float[n]; int[] quelle = new int[n]; boolean[] garde = new boolean[n];
        List<String> tous = mots(phrase), utiles = new ArrayList<>(); List<Integer> teintes = new ArrayList<>();
        for (String m : tous) { int t = teinte(m); if (t >= 0) teintes.add(t); if (!VIDES.contains(m)) utiles.add(m); }
        if (scene != null) {
            double s = 0, c = 0; for (int i = 0; i < n; i++) { float d = 0; int o = i * DIM; for (int k = 0; k < DIM; k++) d += vec[o + k] * scene[k]; z[i] = d * norme[i]; s += z[i]; c += (double) z[i] * z[i]; }
            double moy = s / n, ec = Math.sqrt(Math.max(1e-9, c / n - moy * moy)); for (int i = 0; i < n; i++) z[i] = (float) ((z[i] - moy) / ec);
        }
        // Text: each word counts by its rarity in the gallery, and the whole sentence in order counts extra.
        float[] lu = accord(utiles); String suite = " " + String.join(" ", tous) + " ";
        for (int i = 0; i < n; i++) {
            quelle[i] = -1; for (int t : teintes) { float p = Math.min(1, (coul[i][t] & 255) / 255f / .45f); if (p > .18f && p > part[i]) { part[i] = p; quelle[i] = t; } }
            float ecrit = 4 * lu[i] + (tous.size() > 1 && lu[i] > .5f && (" " + simple(texte[i]) + " ").contains(suite) ? 3 : 0), peint = 0; for (int t : teintes) { float p = (coul[i][t] & 255) / 255f; if (p > .08f) peint += 1.8f * Math.min(1, p / .45f); }
            note[i] = mode == TEXTE ? ecrit : mode == SCENE ? z[i] : mode == COULEUR ? 10 * peint + z[i] : z[i] + ecrit + peint;
            garde[i] = mode == TEXTE ? lu[i] > 0 : mode == SCENE ? scene != null : mode == COULEUR ? peint > 0 : scene != null || lu[i] > 0 || peint > 0;
        }
        // In quotes: the text must be in the image, if it exists anywhere.
        java.util.regex.Matcher g = java.util.regex.Pattern.compile("[\"«“]([^\"»”]+)[\"»”]").matcher(phrase);
        if (g.find()) { List<String> q = mots(g.group(1)); float[] a = accord(q); boolean un = false; for (float x : a) un |= x > .6f; if (un) for (int i = 0; i < n; i++) if (a[i] <= .6f) garde[i] = false; }
        PriorityQueue<Integer> f = new PriorityQueue<>((x, y) -> Float.compare(note[x], note[y]));
        for (int i = 0; i < n; i++) if (garde[i]) { if (f.size() < max) f.add(i); else if (note[i] > note[f.peek()]) { f.poll(); f.add(i); } }
        while (!f.isEmpty()) { int i = f.poll(); r.add(new Resultat(ids[i], note[i], Math.max(0, Math.min(1, z[i] / 5)), lu[i], part[i], quelle[i])); } Collections.reverse(r); return r;
    }
    /** For each image, the share of these words that can be read on it, from 0 to 1, allowing small reading errors. The words of the gallery are gone through only once, whatever the length of the sentence. */
    private float[] accord(List<String> phrase) {
        String[] q = new LinkedHashSet<>(phrase).toArray(new String[0]); float[] r = new float[n]; float[][] ici = new float[q.length][]; int[] df = new int[q.length]; long[] lettres = new long[q.length]; for (int k = 0; k < q.length; k++) lettres[k] = lettres(q[k]);
        for (Map.Entry<String, BitSet> e : mots.entrySet()) {
            String m = e.getKey(); long l = lettres(m);
            for (int k = 0; k < q.length; k++) { float w = proche(q[k], lettres[k], m, l); if (w == 0) continue; if (ici[k] == null) ici[k] = new float[n]; float[] c = ici[k]; BitSet b = e.getValue(); for (int i = b.nextSetBit(0); i >= 0; i = b.nextSetBit(i + 1)) { if (c[i] == 0) df[k]++; if (w > c[i]) c[i] = w; } }
        }
        float total = 0; for (int k = 0; k < q.length; k++) { float idf = (float) Math.log(1 + (double) n / Math.max(1, df[k])); total += idf; if (df[k] > 0) for (int i = 0; i < n; i++) r[i] += idf * ici[k][i]; }
        if (total > 0) for (int i = 0; i < n; i++) r[i] /= total; return r;
    }
    /** The letters of a word, one bit each. Two letters may share a bit: that only lets more words through to the full comparison. */
    private static long lettres(String m) { long r = 0; for (int i = 0; i < m.length(); i++) r |= 1L << m.charAt(i); return r; }
    static float proche(String q, String m) { return proche(q, lettres(q), m, lettres(m)); }
    private static float proche(String q, long x, String m, long y) {
        // Each error brings at most one letter that the other word does not have: this rules out most words without comparing them.
        int a = q.length(), max = a < 4 ? 0 : a < 8 ? 1 : 2; if (Long.bitCount(x & ~y) > max) return 0;
        if (q.equals(m)) return 1; int b = m.length(); if (a < 3) return 0; if (b > a && m.startsWith(q)) return .8f;
        if (max == 0 || Math.abs(a - b) > max || Long.bitCount(y & ~x) > max) return 0;
        int[] p = new int[b + 1], c = new int[b + 1]; for (int j = 0; j <= b; j++) p[j] = j;
        for (int i = 1; i <= a; i++) { c[0] = i; int mini = i; for (int j = 1; j <= b; j++) { c[j] = Math.min(Math.min(c[j - 1], p[j]) + 1, p[j - 1] + (q.charAt(i - 1) == m.charAt(j - 1) ? 0 : 1)); mini = Math.min(mini, c[j]); } if (mini > max) return 0; int[] t = p; p = c; c = t; }
        return p[b] <= max ? .6f : 0;
    }
}

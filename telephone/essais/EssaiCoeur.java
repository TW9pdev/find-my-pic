package fr.tw9p.findmeme;
import java.nio.*; import java.nio.file.*; import java.util.*;
/** Core tests, run on a PC. Arguments: mots.bin, expected token ids (sentence, tab, ids). */
class EssaiCoeur {
    static int rates; static void ok(boolean b, String s) { if (!b) { rates++; System.out.println("FAILED " + s); } }
    public static void main(String[] a) throws Exception {
        long t = System.nanoTime(); Decoupeur d = new Decoupeur(ByteBuffer.wrap(Files.readAllBytes(Paths.get(a[0])))); System.out.println("tokenizer ready in " + (System.nanoTime() - t) / 1000000 + " ms");
        for (String l : Files.readAllLines(Paths.get(a[1]))) { String[] x = l.split("\t"); if (x[1].equals("?")) { d.decouper(x[0]); continue; } String[] v = x[1].split(" "); long[] r = d.decouper(x[0]); for (int i = 0; i < v.length; i++) if (r[i] != Long.parseLong(v[i])) { ok(false, x[0] + " " + Arrays.toString(r)); break; } }
        Recherche r = new Recherche(); Random h = new Random(1); String[] m = "quand reviens lundi matin vacances chat chien travail école dormir manger argent copain prof bac ".split(" ");
        for (int i = 0; i < 20000; i++) { short[] v = new short[768]; for (int k = 0; k < 768; k++) v[k] = (short) (h.nextGaussian() * 3000); StringBuilder s = new StringBuilder(); for (int k = 0; k < 8; k++) s.append(m[h.nextInt(m.length)]).append(h.nextInt(3) == 0 ? h.nextInt(9999) + "" : "").append(' '); byte[] c = new byte[11]; c[4] = (byte) 200; r.mettre(i, s.toString(), v, c); }
        short[] z = new short[768]; z[5] = 30000; byte[] jaune = new byte[11]; jaune[2] = (byte) 250; r.mettre(777777, "Quand t'as pas REVISÉ le brevet", z, jaune);
        float[] q = new float[768]; q[5] = 1; for (int i = 0; i < 20; i++) r.chercher("chat du lundi jaune", q, 0, 200);
        t = System.nanoTime(); for (int i = 0; i < 10; i++) r.chercher("chat du lundi jaune", q, 0, 200); System.out.println("search in 20,001 images: " + (System.nanoTime() - t) / 10000000 + " ms");
        ok(r.chercher("quand t'as pas révisé", null, 0, 5).get(0).id == 777777, "accented text"); ok(r.chercher("revise brevt", null, 0, 5).get(0).id == 777777, "reading error"); ok(r.chercher("fond jaune", null, 0, 5).get(0).id == 777777 && r.chercher("yellow background", null, 0, 5).get(0).id == 777777, "colour"); ok(r.chercher("n'importe", q, 0, 5).get(0).id == 777777, "scene"); ok(r.chercher("« revisé »", q, 0, 500).size() == 1, "quotes");
        ok(r.chercher("quand jaune", q, Recherche.COULEUR, 5).get(0).id == 777777 && r.chercher("brevet", q, Recherche.TEXTE, 50).size() == 1 && r.chercher("rien", q, Recherche.SCENE, 5).get(0).id == 777777, "filters"); Recherche.Resultat w = r.chercher("brevet jaune", q, 0, 1).get(0); ok(w.lu > .4f && w.scene > .9f && w.couleur == 2 && w.teinte > .9f, "reasons");
        r.ecrire(777777, "phrase tardive"); ok(r.chercher("tardive", q, Recherche.TEXTE, 5).get(0).id == 777777 && r.chercher("brevet", q, Recherche.TEXTE, 5).isEmpty(), "late text"); List<Long> o = new ArrayList<>(Arrays.asList(424242L, 5L, 777777L)); r.ranger(o, q); ok(o.get(0) == 777777, "reading order");
        r.retirer(777777); ok(r.taille() == 20000 && r.chercher("fond jaune", null, 0, 5).isEmpty() && r.chercher("brevet", null, 0, 5).isEmpty(), "removal"); for (int i = 0; i < 20000; i++) r.retirer(i); ok(r.taille() == 0 && r.chercher("chat", q, 0, 5).isEmpty(), "emptying");
        ok(Pixels.couleur(250, 220, 30) == 2 && Pixels.couleur(20, 60, 200) == 4 && Pixels.couleur(110, 65, 25) == 7 && Pixels.couleur(255, 255, 255) == 9 && Pixels.couleur(200, 15, 20) == 0 && Pixels.couleur(120, 120, 122) == 10 && Pixels.couleur(250, 238, 205) == 9 && Pixels.couleur(255, 140, 160) == 6, "hues");
        System.out.println(rates == 0 ? "ALL GOOD" : rates + " tests failed"); if (rates > 0) System.exit(1);
    }
}

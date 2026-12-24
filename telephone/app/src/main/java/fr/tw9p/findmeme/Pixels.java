package fr.tw9p.findmeme;

/** Image reduction and dominant colours, with no Android dependency. */
final class Pixels {
    static final String[] COULEURS = {"rouge", "orange", "jaune", "vert", "bleu", "violet", "rose", "marron", "noir", "blanc", "gris"};

    /** Reduces to t x t with a triangle filter, as in the training of the model; output is all red, then green, then blue, from 0 to 255. */
    static float[] reduire(int[] px, int l, int h, int t) {
        int[] dx = new int[t], dy = new int[t]; float[][] px1 = poids(l, t, dx), py = poids(h, t, dy); float[] m = new float[3 * t * h], r = new float[3 * t * t];
        for (int y = 0; y < h; y++) for (int x = 0; x < t; x++) {
            float a = 0, b = 0, c = 0; float[] p = px1[x]; int o = y * l + dx[x];
            for (int k = 0; k < p.length; k++) { int v = px[o + k]; a += p[k] * (v >> 16 & 255); b += p[k] * (v >> 8 & 255); c += p[k] * (v & 255); }
            int q = 3 * (y * t + x); m[q] = a; m[q + 1] = b; m[q + 2] = c;
        }
        for (int y = 0; y < t; y++) { float[] p = py[y]; for (int x = 0; x < t; x++) for (int c = 0; c < 3; c++) { float s = 0; for (int k = 0; k < p.length; k++) s += p[k] * m[3 * ((dy[y] + k) * t + x) + c]; r[c * t * t + y * t + x] = s; } }
        return r;
    }
    private static float[][] poids(int n, int t, int[] debut) {
        double e = (double) n / t, f = Math.max(e, 1); float[][] r = new float[t][];
        for (int i = 0; i < t; i++) {
            double c = (i + .5) * e; int a = Math.max(0, (int) (c - f + .5)), b = Math.min(n, (int) (c + f + .5)); double[] w = new double[b - a]; double s = 0;
            for (int k = a; k < b; k++) { w[k - a] = Math.max(0, 1 - Math.abs((k + .5 - c) / f)); s += w[k - a]; }
            r[i] = new float[b - a]; for (int k = 0; k < w.length; k++) r[i][k] = (float) (w[k] / s); debut[i] = a;
        }
        return r;
    }
    /** Share of each colour in the image, from 0 to 255. */
    static byte[] couleurs(float[] p, int t) {
        int n = t * t; int[] c = new int[COULEURS.length]; for (int i = 0; i < n; i++) c[couleur(p[i], p[n + i], p[2 * n + i])]++;
        byte[] r = new byte[c.length]; for (int i = 0; i < c.length; i++) r[i] = (byte) Math.round(255f * c[i] / n); return r;
    }
    static int couleur(float r, float v, float b) {
        float x = Math.max(r, Math.max(v, b)), d = x - Math.min(r, Math.min(v, b)), s = x == 0 ? 0 : d / x;
        if (x < 45) return 8; if (s < (x > 200 ? .25f : .15f) || d < 22) return x > 205 ? 9 : x < 70 ? 8 : 10;
        float t = x == r ? 60 * (((v - b) / d + 6) % 6) : x == v ? 60 * ((b - r) / d + 2) : 60 * ((r - v) / d + 4);
        if (t < 45 && t >= 12 && x < 165) return 7;
        if (t >= 335 || t < 12) return s < .5f && x > 170 ? 6 : 0;
        return t < 42 ? 1 : t < 68 ? 2 : t < 165 ? 3 : t < 255 ? 4 : t < 290 ? 5 : 6;
    }
}

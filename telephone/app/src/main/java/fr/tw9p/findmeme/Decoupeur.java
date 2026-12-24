package fr.tw9p.findmeme;

import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Découpe une phrase en numéros de mots pour l'encodeur de texte (BPE de Gemma, réduit à l'écriture latine). */
final class Decoupeur {
    static final int LONG = 64;
    private final int[] octets = new int[256]; private final Map<Integer, Integer> seuls;
    private final long[] cles; private final int[] rangs, donne;

    Decoupeur(ByteBuffer b) {
        b.order(ByteOrder.LITTLE_ENDIAN); int n = b.getInt(), m = b.getInt(); IntBuffer i = b.asIntBuffer(); i.get(octets);
        int[] c = new int[n], v = new int[n]; i.get(c); i.get(v); seuls = new HashMap<>(n * 2); for (int k = 0; k < n; k++) seuls.put(c[k], v[k]);
        b.position(b.position() + (256 + 2 * n) * 4); cles = new long[m]; b.asLongBuffer().get(cles); b.position(b.position() + m * 8);
        i = b.asIntBuffer(); rangs = new int[m]; donne = new int[m]; i.get(rangs); i.get(donne);
    }
    /** Toujours 64 numéros : les mots, la fin (1), puis du vide (0). */
    long[] decouper(String s) {
        s = s.toLowerCase(Locale.ROOT).replace(' ', '▁'); int[] t = new int[s.length() * 4 + 4]; int n = 0;
        for (int i = 0; i < s.length(); ) {
            int c = s.codePointAt(i); i += Character.charCount(c); Integer v = seuls.get(c);
            if (v != null) t[n++] = v; else for (byte o : new String(Character.toChars(c)).getBytes(StandardCharsets.UTF_8)) t[n++] = octets[o & 255];
        }
        while (n > 1) {
            int mieux = Integer.MAX_VALUE, ou = -1, quoi = 0;
            for (int i = 0; i + 1 < n; i++) { int k = Arrays.binarySearch(cles, (long) t[i] << 20 | t[i + 1]); if (k >= 0 && rangs[k] < mieux) { mieux = rangs[k]; ou = i; quoi = donne[k]; } }
            if (ou < 0) break; t[ou] = quoi; System.arraycopy(t, ou + 2, t, ou + 1, n - ou - 2); n--;
        }
        long[] r = new long[LONG]; n = Math.min(n, LONG - 1); for (int i = 0; i < n; i++) r[i] = t[i]; r[n] = 1; return r;
    }
}

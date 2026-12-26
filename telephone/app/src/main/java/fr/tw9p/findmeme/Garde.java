package fr.tw9p.findmeme;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Protects the analysis from pictures made to crash it. A picture is written down before it is opened and crossed out after:
 * if the app dies in between, the next start knows which one it was. After two failures it is given up.
 * Plain file writes survive the death of the app and cost almost nothing.
 */
final class Garde {
    /** What can be under way at the same time: opening a picture, reading the text of another one. */
    static final int OUVRIR = 0, TEXTE = 1;
    /** Pixels allowed for camera formats (more than any phone camera takes), then for the others, which often have to be opened in full. */
    static final long PHOTO = 250_000_000, AUTRE = 100_000_000; private static final Set<String> PHOTOS = new HashSet<>(Arrays.asList("image/jpeg", "image/heic", "image/heif", "image/x-adobe-dng"));
    /** A size that cannot be read counts as oversized. */
    static boolean demesuree(int l, int h, String type) { return l <= 0 || h <= 0 || (long) l * h > (PHOTOS.contains(type) ? PHOTO : AUTRE); }

    private final File cours, liste; private final long[] ids = {-1, -1}; private final Set<Long> echecs = new TreeSet<>();
    /** Pictures that failed twice, to be given up by the next analysis. */
    final Set<Long> abandons = new HashSet<>();

    Garde(File dossier) {
        cours = new File(dossier, "en-cours"); liste = new File(dossier, "echecs"); for (long i : lire(liste)) if (i < 0) abandons.add(-i); else echecs.add(i); Set<Long> morts = new HashSet<>(lire(cours)); morts.remove(-1L);
        for (long i : morts) if (!echecs.add(i)) { echecs.remove(i); abandons.add(i); }
        // The list goes first: dying between the two only counts a failure twice, never loses one.
        if (!morts.isEmpty()) { sauver(); noter(); }
    }
    synchronized void debut(int quoi, long id) { ids[quoi] = id; noter(); }
    synchronized void fin(int quoi) { long i = ids[quoi]; ids[quoi] = -1; noter(); if (echecs.remove(i)) sauver(); }
    synchronized void abandonne(long id) { if (abandons.remove(id)) sauver(); }
    /** Pictures to give up are written as negative numbers, and stay until it is really done. */
    private void sauver() { Set<Long> tout = new TreeSet<>(echecs); for (long i : abandons) tout.add(-i); ecrire(liste, tout); }
    private void noter() { ecrire(cours, Arrays.asList(ids[0], ids[1])); }
    /** A damaged file must never prevent the app from starting. */
    private static List<Long> lire(File f) { List<Long> r = new ArrayList<>(); try { for (String s : new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).trim().split("\\s+")) r.add(Long.parseLong(s)); } catch (IOException | NumberFormatException ignore) { } return r; }
    private static void ecrire(File f, Collection<Long> l) { StringBuilder s = new StringBuilder(); for (long i : l) s.append(i).append('\n'); try { Files.write(f.toPath(), s.toString().getBytes(StandardCharsets.UTF_8)); } catch (IOException ignore) { } }
}

package fr.tw9p.findmeme;

import android.content.Context;
import java.time.*;
import java.time.format.*;
import java.util.Locale;

/** French or English. Follows the phone until the user picks one in the settings. */
final class Langue {
    static volatile boolean en;
    static void lire(Context c) { en = c.getSharedPreferences("langue", 0).getBoolean("en", !Locale.getDefault().getLanguage().equals("fr")); }
    static void choisir(Context c, boolean anglais) { en = anglais; c.getSharedPreferences("langue", 0).edit().putBoolean("en", anglais).apply(); }
    static String t(String fr, String anglais) { return en ? anglais : fr; }
    static Locale locale() { return en ? Locale.UK : Locale.FRANCE; }
    static String cite(String s) { return en ? "“" + s + "”" : "« " + s + " »"; }
    static String jour(long ms) {
        LocalDate d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate(); long j = LocalDate.now().toEpochDay() - d.toEpochDay();
        return j <= 0 ? t("Aujourd’hui", "Today") : j == 1 ? t("Hier", "Yesterday") : j < 7 ? t("Il y a " + j + " jours", j + " days ago") : d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale()));
    }
}

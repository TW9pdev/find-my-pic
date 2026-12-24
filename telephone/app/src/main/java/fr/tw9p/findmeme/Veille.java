package fr.tw9p.findmeme;

import android.app.job.*;
import android.content.*;
import android.provider.MediaStore;

/** Woken by Android when an image arrives in the gallery: the index is up to date before the app is even opened. */
public final class Veille extends JobService implements Moteur.Suivi {
    private JobParameters p;
    static void poser(Context c) {
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(7, new ComponentName(c, Veille.class)).addTriggerContentUri(new JobInfo.TriggerContentUri(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS)).setTriggerContentUpdateDelay(5000).setTriggerContentMaxDelay(60000).setRequiresBatteryNotLow(true).build());
    }
    @Override public boolean onStartJob(JobParameters q) { if (!Moteur.autorise(this)) return false; p = q; Moteur m = Moteur.de(this); m.suivis.add(this); m.analyser(); return true; }
    @Override public void change() { Moteur m = Moteur.de(this); if (p != null && !m.analyse) finir(); }
    private void finir() { Moteur.de(this).suivis.remove(this); JobParameters q = p; p = null; poser(this); jobFinished(q, false); }
    @Override public boolean onStopJob(JobParameters q) { Moteur m = Moteur.de(this); m.suivis.remove(this); p = null; if (m.suivis.isEmpty()) m.arreter(); poser(this); return false; }
}

package fr.tw9p.findmeme;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/** Garde l'app en vie pendant la première analyse, avec une notification d'avancement. S'arrête dès que c'est fini. */
public final class ServiceAnalyse extends Service implements Moteur.Suivi {
    private Moteur m;
    static void lancer(Context c) { try { c.startForegroundService(new Intent(c, ServiceAnalyse.class)); } catch (RuntimeException e) { Moteur.de(c).analyser(); } }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate(); m = Moteur.de(this); getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("analyse", "Analyse des images", NotificationManager.IMPORTANCE_LOW));
        int type = Build.VERSION.SDK_INT >= 35 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING : ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC; startForeground(1, avis(), type); m.suivis.add(this);
    }
    @Override public int onStartCommand(Intent i, int f, int id) { if (i != null && "stop".equals(i.getAction())) { m.arreter(); stopSelf(); } else m.analyser(); return START_NOT_STICKY; }
    private Notification avis() {
        PendingIntent ouvrir = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE), stop = PendingIntent.getService(this, 1, new Intent(this, ServiceAnalyse.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "analyse").setSmallIcon(R.drawable.loupe).setContentTitle("Analyse de tes images").setContentText(m.total == 0 ? "Préparation…" : m.lit() ? "Lecture des textes : " + (m.textesTotal - m.aLire.size()) + " sur " + m.textesTotal : m.faites + " sur " + m.total).setProgress(Math.max(1, m.lit() ? m.textesTotal : m.total), m.lit() ? m.textesTotal - m.aLire.size() : m.faites, m.total == 0).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(ouvrir).addAction(new Notification.Action.Builder(null, "Arrêter", stop).build()).build();
    }
    private long dernier;
    @Override public void change() { if (!m.analyse) { stopSelf(); return; } long t = SystemClock.elapsedRealtime(); if (t - dernier > 1500) { dernier = t; getSystemService(NotificationManager.class).notify(1, avis()); } }
    /** Android limite la durée par jour : l'analyse reprendra à la prochaine ouverture. */
    @Override public void onTimeout(int id, int type) { m.arreter(); stopSelf(); }
    @Override public void onDestroy() { m.suivis.remove(this); super.onDestroy(); }
}

package es.loteria.tracker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.ZoneId

/** Programa una alarma 5 minutos antes de cada sorteo para arrancar la vigilancia. */
object Scheduler {
    private val ZONA = ZoneId.of("Europe/Madrid")

    private fun alarma(ctx: Context, s: Sorteo): PendingIntent = PendingIntent.getBroadcast(
        ctx, s.ordinal,
        Intent(ctx, AlarmReceiver::class.java).putExtra("sorteo", s.name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun programar(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val auto = Repo.datos.value.ajustes.vigilanciaAuto
        for (s in Sorteo.entries) {
            val pi = alarma(ctx, s)
            val disparo = s.inicio.atZone(ZONA).minusMinutes(5).toInstant().toEpochMilli()
            if (auto && disparo > System.currentTimeMillis()) {
                // setAlarmClock no necesita permiso especial y se ejecuta aunque el móvil esté en Doze.
                val mostrar = PendingIntent.getActivity(
                    ctx, 100 + s.ordinal, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(disparo, mostrar), pi)
            } else {
                am.cancel(pi)
            }
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        Notifier.canales(context)
        val sorteo = intent.getStringExtra("sorteo")?.let { runCatching { Sorteo.valueOf(it) }.getOrNull() } ?: return
        try {
            VigilanciaService.iniciar(context, sorteo)
        } catch (e: Exception) {
            // Android puede negar arrancar un servicio en primer plano desde segundo plano.
            Notifier.avisoIniciar(context, sorteo)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Repo.init(context)
        Scheduler.programar(context)
    }
}

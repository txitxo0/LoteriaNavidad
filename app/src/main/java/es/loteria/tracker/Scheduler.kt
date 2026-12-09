package es.loteria.tracker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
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
                val mostrar = PendingIntent.getActivity(
                    ctx, 100 + s.ordinal, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                )
                programarAlarma(am, disparo, mostrar, pi)
            } else {
                am.cancel(pi)
            }
        }
    }

    private fun programarAlarma(am: AlarmManager, disparo: Long, mostrar: PendingIntent, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            programarInexacta(am, disparo, pi)
            return
        }

        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(disparo, mostrar), pi)
        } catch (e: SecurityException) {
            Log.w(TAG, "No se pudo programar una alarma exacta; se usará una inexacta", e)
            programarInexacta(am, disparo, pi)
        }
    }

    private fun programarInexacta(am: AlarmManager, disparo: Long, pi: PendingIntent) {
        Log.w(TAG, "Acceso a alarmas exactas no disponible; la alarma automática puede retrasarse")
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, disparo, pi)
    }

    private const val TAG = "Scheduler"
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

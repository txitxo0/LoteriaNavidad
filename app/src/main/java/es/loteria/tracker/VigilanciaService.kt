package es.loteria.tracker

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Servicio en primer plano que consulta cada minuto. Antes de que empiece el sorteo solo
 * pregunta por el estado (una petición por minuto); en cuanto arranca, comprueba tus números.
 * Se detiene solo cuando el sorteo ha terminado.
 */
class VigilanciaService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Repo.init(applicationContext)
        Notifier.canales(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sorteo = intent?.getStringExtra(EXTRA_SORTEO)?.let { runCatching { Sorteo.valueOf(it) }.getOrNull() }
            ?: Sorteo.NAVIDAD

        ServiceCompat.startForeground(
            this, ID_FGS, notificacion(sorteo, "Esperando datos…"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        _activo.value = sorteo
        adquirirWakeLock()

        job?.cancel()
        job = scope.launch {
            while (isActive) {
                val status = Checker.ciclo(applicationContext, sorteo)
                val hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                val texto = when {
                    status < 0 -> "Sin conexión con la API · reintentando ($hora)"
                    else -> "${estadoTexto(status)} · última comprobación $hora"
                }
                actualizarNotificacion(sorteo, texto)
                if (status >= 2) {
                    Notifier.publicar(
                        applicationContext, Notifier.CH_AVISO, 9100 + sorteo.ordinal,
                        "Sorteo de ${sorteo.etiqueta} terminado",
                        "He dejado de vigilar. Abre el resumen para ver tus ganancias y deudas.",
                    )
                    break
                }
                delay(INTERVALO_MS)
            }
            stopSelf()
        }
        return START_REDELIVER_INTENT
    }

    /** Android 15 limita el tiempo de los servicios dataSync: paramos limpiamente. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        _activo.value = null
        job?.cancel()
        scope.cancel()
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        super.onDestroy()
    }

    private fun adquirirWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "loteria:vigilancia").apply {
            acquire(5 * 60 * 60 * 1000L)
        }
    }

    private fun notificacion(sorteo: Sorteo, texto: String) =
        Notifier.constructor(this, Notifier.CH_VIGILANCIA, "Vigilando la Lotería de ${sorteo.etiqueta}", texto)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .build()

    @SuppressLint("MissingPermission")
    private fun actualizarNotificacion(sorteo: Sorteo, texto: String) {
        NotificationManagerCompat.from(this).notify(ID_FGS, notificacion(sorteo, texto))
    }

    companion object {
        private const val ID_FGS = 1
        private const val EXTRA_SORTEO = "sorteo"
        private const val INTERVALO_MS = 60_000L

        private val _activo = MutableStateFlow<Sorteo?>(null)

        /** Sorteo que se está vigilando ahora mismo, o null. */
        val activo: StateFlow<Sorteo?> = _activo

        fun iniciar(ctx: Context, sorteo: Sorteo) {
            ContextCompat.startForegroundService(
                ctx, Intent(ctx, VigilanciaService::class.java).putExtra(EXTRA_SORTEO, sorteo.name),
            )
        }

        fun detener(ctx: Context) {
            ctx.stopService(Intent(ctx, VigilanciaService::class.java))
        }
    }
}

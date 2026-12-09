package es.loteria.tracker

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    const val CH_PREMIOS = "premios"
    const val CH_GORDO = "gordo"
    const val CH_VIGILANCIA = "vigilancia"
    const val CH_AVISO = "aviso"

    fun canales(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_PREMIOS, "Premios en tus números", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CH_GORDO, "El Gordo", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CH_AVISO, "Avisos", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CH_VIGILANCIA, "Vigilancia en segundo plano", NotificationManager.IMPORTANCE_LOW),
            ),
        )
    }

    fun abrirApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun constructor(ctx: Context, canal: String, titulo: String, texto: String): NotificationCompat.Builder =
        NotificationCompat.Builder(ctx, canal)
            .setSmallIcon(R.drawable.ic_stat_loteria)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrirApp(ctx))
            .setAutoCancel(true)

    @SuppressLint("MissingPermission")
    fun publicar(ctx: Context, canal: String, id: Int, titulo: String, texto: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(id, constructor(ctx, canal, titulo, texto).build())
    }

    fun avisoIniciar(ctx: Context, sorteo: Sorteo) = publicar(
        ctx, CH_AVISO, 9000 + sorteo.ordinal,
        "Empieza el sorteo de ${sorteo.etiqueta}",
        "No he podido arrancar la vigilancia sola. Toca para abrir la app y pulsa «Iniciar vigilancia».",
    )
}

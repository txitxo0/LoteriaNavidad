package es.loteria.tracker

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs

// ───────────────────────── Números ─────────────────────────

@Composable
fun TabNumeros(
    boletos: List<Boleto>,
    resultados: Map<String, Resultado>,
    mostrandoBusqueda: Boolean,
    busqueda: String,
    onBusquedaCambio: (String) -> Unit,
    onEditar: (Boleto) -> Unit,
    onBorrar: (Boleto) -> Unit,
) {
    var aBorrar by remember { mutableStateOf<Boleto?>(null) }
    val boletosVisibles = remember(boletos, busqueda) {
        if (busqueda.isBlank()) boletos
        else boletos.filter { num5(it.numero).contains(busqueda) }
    }

    if (boletos.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center) {
            Text("Aún no has añadido ningún número.", style = MaterialTheme.typography.titleMedium)
            Text(
                "Pulsa + para añadir un número con lo que juegas y con quién lo compartes.",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp),
            )
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            if (mostrandoBusqueda) {
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { onBusquedaCambio(it.filter { caracter -> caracter in '0'..'9' }.take(5)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    label = { Text("Buscar número") },
                    placeholder = { Text("Ej. 12345") },
                    trailingIcon = {
                        if (busqueda.isNotEmpty()) {
                            IconButton(onClick = { onBusquedaCambio("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            if (boletosVisibles.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No hay números que coincidan con \"$busqueda\".", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(boletosVisibles, key = { it.id }) { b ->
                        TarjetaBoleto(b, resultados[clave(b.sorteo, b.numero)]?.premioDecimo ?: 0.0, onEditar, { aBorrar = b })
                    }
                }
            }
        }
    }

    aBorrar?.let { b ->
        AlertDialog(
            onDismissRequest = { aBorrar = null },
            title = { Text("¿Borrar el ${num5(b.numero)}?") },
            text = { Text("Se quita de la lista y de las cuentas.") },
            confirmButton = { TextButton(onClick = { onBorrar(b); aBorrar = null }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { aBorrar = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TarjetaBoleto(b: Boleto, premio: Double, onEditar: (Boleto) -> Unit, onBorrar: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(num5(b.numero), style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Monospace)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text("Jugado ${eur(b.importeTotal)} · mi parte ${eur(b.miImporte)}", style = MaterialTheme.typography.bodyMedium)
                if (b.participantes.isNotEmpty()) {
                    Text(
                        "Con " + b.participantes.joinToString(", ") { "${it.nombre} (${eur(it.importe)})" },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!b.custodio.isNullOrBlank()) {
                    Text("Lo guarda ${b.custodio}", style = MaterialTheme.typography.bodySmall)
                }
                if (b.nota.isNotBlank()) Text(b.nota, style = MaterialTheme.typography.bodySmall)
                if (premio > 0) {
                    Text(
                        "¡Premio! ${eur(premio)} por décimo",
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            IconButton(onClick = { onEditar(b) }) { Icon(Icons.Default.Edit, contentDescription = "Editar") }
            IconButton(onClick = onBorrar) { Icon(Icons.Default.Delete, contentDescription = "Borrar") }
        }
    }
}

// ───────────────────────── Resumen ─────────────────────────

@Composable
fun TabResumen(
    sorteo: Sorteo,
    estado: EstadoSorteo,
    resumen: Cuentas.Resumen,
    retencion: Boolean,
    vigilando: Boolean,
    comprobando: Boolean,
    onComprobar: () -> Unit,
    onVigilancia: () -> Unit,
    onCompartir: (whatsapp: Boolean) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(estadoTexto(estado.status, sorteo), style = MaterialTheme.typography.titleMedium)
                val ultima = if (estado.ultimaComprobacion == 0L) "nunca"
                else DateFormat.getTimeInstance(DateFormat.MEDIUM).format(Date(estado.ultimaComprobacion))
                Text("Última comprobación: $ultima", style = MaterialTheme.typography.bodySmall)
                if (estado.error != null) {
                    Text("Error: ${estado.error}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (estado.gordo != null) {
                    Text("Primer premio: ${num5(estado.gordo)}", style = MaterialTheme.typography.bodyMedium)
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onVigilancia) { Text(if (vigilando) "Detener vigilancia" else "Iniciar vigilancia") }
                    OutlinedButton(onClick = onComprobar, enabled = !comprobando) {
                        Text(if (comprobando) "Comprobando…" else "Comprobar ahora")
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Mi balance", style = MaterialTheme.typography.titleMedium)
                FilaDato("Jugado en total (con todos)", eur(resumen.jugadoTotal))
                FilaDato("Jugado por mí", eur(resumen.miJugado))
                FilaDato(if (retencion) "Premio total (neto)" else "Premio total", eur(resumen.netoTotal))
                FilaDato("Mi parte del premio", eur(resumen.miPremio))
                HorizontalDivider()
                FilaDato("Balance", eur(resumen.miBalance), destacado = true)
            }
        }

        val saldos = resumen.saldos.filter { abs(it.neto) >= 0.005 }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Cuentas con otras personas", style = MaterialTheme.typography.titleMedium)
                if (saldos.isEmpty()) {
                    Text("Nada pendiente de momento.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    saldos.forEach { s ->
                        if (s.neto > 0) FilaDato(s.nombre, "te debe ${eur(s.neto)}")
                        else FilaDato(s.nombre, "le debes ${eur(-s.neto)}")
                    }
                }
            }
        }

        val premiados = resumen.lineas.filter { it.neto > 0 }
        if (premiados.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Números premiados", style = MaterialTheme.typography.titleMedium)
                    premiados.forEach { l ->
                        FilaDato(
                            num5(l.boleto.numero),
                            "${eur(l.premioDecimo)}/décimo · mi parte ${eur(l.miParte)}",
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onCompartir(true) }) {
                Icon(Icons.Default.Share, contentDescription = null)
                Text("WhatsApp", modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(onClick = { onCompartir(false) }) { Text("Otras apps") }
        }
    }
}

@Composable
private fun FilaDato(etiqueta: String, valor: String, destacado: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, fontWeight = if (destacado) FontWeight.Bold else null)
        Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = if (destacado) FontWeight.Bold else null)
    }
}

// ───────────────────────── Ajustes ─────────────────────────

@Composable
fun TabAjustes(
    sorteo: Sorteo,
    ajustes: Ajustes,
    onProbarApi: () -> Unit,
    onReiniciar: () -> Unit,
) {
    val ctx = LocalContext.current
    var confirmarReinicio by remember { mutableStateOf(false) }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(Repo.exportar().toByteArray()) }
            }.onSuccess { Toast.makeText(ctx, "Respaldo guardado", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "No se pudo guardar", Toast.LENGTH_SHORT).show() }
        }
    }
    val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val texto = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                Repo.importar(texto)
            }.onSuccess { Toast.makeText(ctx, "Importados $it números nuevos", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(ctx, "Archivo no válido", Toast.LENGTH_SHORT).show() }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InterruptorFila(
            "Descontar retención de Hacienda",
            "20 % sobre lo que supere 40.000 € por décimo. Los importes de la app serán netos.",
            ajustes.retencion,
        ) { v -> Repo.ajustes { it.copy(retencion = v) } }
        InterruptorFila(
            "Avisar del Gordo",
            "Notificación cuando salga el primer premio, aunque no lo tengas.",
            ajustes.avisarGordo,
        ) { v -> Repo.ajustes { it.copy(avisarGordo = v) } }
        InterruptorFila(
            "Arrancar la vigilancia sola",
            "Alarma 5 minutos antes de cada sorteo (22 dic y 6 ene).",
            ajustes.vigilanciaAuto,
        ) { v ->
            Repo.ajustes { it.copy(vigilanciaAuto = v) }
            Scheduler.programar(ctx.applicationContext)
        }

        HorizontalDivider()
        Text("Fiabilidad en segundo plano", style = MaterialTheme.typography.titleMedium)
        Text(
            "Para que el móvil no duerma la app durante el sorteo, quítala de la optimización de batería.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(onClick = {
            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }) { Text("Ajustes de batería") }

        HorizontalDivider()
        Text("Datos", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { exportar.launch("loteria-respaldo.json") }) { Text("Exportar") }
            OutlinedButton(onClick = { importar.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Importar") }
        }
        OutlinedButton(onClick = onProbarApi) { Text("Probar la fuente (${sorteo.etiqueta})") }
        OutlinedButton(onClick = { confirmarReinicio = true }) { Text("Borrar resultados de ${sorteo.etiqueta}") }
    }

    if (confirmarReinicio) {
        AlertDialog(
            onDismissRequest = { confirmarReinicio = false },
            title = { Text("¿Borrar resultados de ${sorteo.etiqueta}?") },
            text = { Text("Se olvidan los premios ya detectados (tus números se mantienen). Útil para empezar un año nuevo.") },
            confirmButton = { TextButton(onClick = { onReiniciar(); confirmarReinicio = false }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmarReinicio = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun InterruptorFila(titulo: String, descripcion: String, valor: Boolean, onCambio: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(descripcion, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = valor, onCheckedChange = onCambio)
    }
}

package es.loteria.tracker

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private class FilaPersona(nombre: String = "", importe: String = "") {
    var nombre by mutableStateOf(nombre)
    var importe by mutableStateOf(importe)
}

private fun String.aDouble(): Double? = trim().replace(',', '.').toDoubleOrNull()

private fun Double.texto(): String =
    if (this == kotlin.math.floor(this)) toLong().toString() else toString()

@Composable
fun BoletoDialog(
    inicial: Boleto?,
    sorteo: Sorteo,
    nombresConocidos: List<String>,
    grupos: List<Grupo>,
    numerosExistentes: List<Int>,
    lecturaEnCurso: Boolean,
    candidatosDetectados: List<Int>,
    errorLectura: String?,
    onLeerFoto: () -> Unit,
    onAbrirCamara: () -> Unit,
    onLimpiarLectura: () -> Unit,
    onGuardar: (Boleto, String?) -> Unit,
    onCerrar: () -> Unit,
) {
    var numero by remember { mutableStateOf(inicial?.numero?.toString() ?: "") }
    var importe by remember { mutableStateOf((inicial?.importeTotal ?: DECIMO).texto()) }
    var nota by remember { mutableStateOf(inicial?.nota ?: "") }
    var custodio by remember { mutableStateOf(inicial?.custodio.orEmpty()) }
    var grupoNombre by remember {
        mutableStateOf(grupos.firstOrNull { it.id == inicial?.grupoId }?.nombre ?: "")
    }
    val filas = remember {
        mutableStateListOf<FilaPersona>().also { l ->
            inicial?.participantes?.forEach { l.add(FilaPersona(it.nombre, it.importe.texto())) }
        }
    }

    val n = numero.toIntOrNull()
    val total = importe.aDouble()
    val aportes = filas.map { it.importe.aDouble() }
    val sumaAportes = aportes.sumOf { it ?: 0.0 }

    val error: String? = when {
        n == null || n !in 0..99999 -> "El número debe estar entre 0 y 99999"
        inicial == null && n in numerosExistentes -> "Ya tienes el ${num5(n)} en esta lista (edítalo)"
        total == null || total <= 0 -> "Indica cuánto juegas en total"
        filas.any { it.nombre.isBlank() || (it.importe.aDouble() ?: 0.0) <= 0 } -> "Cada persona necesita nombre e importe"
        sumaAportes > total + 0.001 -> "Las aportaciones (${eur(sumaAportes)}) superan lo jugado (${eur(total)})"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (inicial == null) "Nuevo número" else "Editar ${num5(inicial.numero)}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = numero, onValueChange = { v -> numero = v.filter { it.isDigit() }.take(5) },
                        label = { Text("Número") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = importe, onValueChange = { importe = it },
                        label = { Text("Jugado (€)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Leer del décimo (opcional)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = onLeerFoto,
                        enabled = !lecturaEnCurso,
                        label = { Text("Elegir foto") },
                    )
                    AssistChip(
                        onClick = onAbrirCamara,
                        enabled = !lecturaEnCurso,
                        label = { Text("Usar cámara") },
                    )
                }
                if (lecturaEnCurso) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        Text("Leyendo la imagen en este dispositivo…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (candidatosDetectados.isNotEmpty()) {
                    Text("Confirma el número detectado:", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        candidatosDetectados.forEach { candidato ->
                            AssistChip(
                                onClick = {
                                    numero = num5(candidato)
                                    onLimpiarLectura()
                                },
                                label = { Text(num5(candidato)) },
                            )
                        }
                    }
                }
                if (errorLectura != null) {
                    Text(errorLectura, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Text("Con quién lo juegas", style = MaterialTheme.typography.titleSmall)
                filas.forEachIndexed { i, f ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = f.nombre, onValueChange = { f.nombre = it },
                            label = { Text("Nombre") }, singleLine = true, modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = f.importe, onValueChange = { f.importe = it },
                            label = { Text("€") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.width(88.dp),
                        )
                        IconButton(onClick = { filas.removeAt(i) }) {
                            Icon(Icons.Default.Close, contentDescription = "Quitar")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { filas.add(FilaPersona()) }, label = { Text("+ Persona") })
                }
                val sugeridos = nombresConocidos.filter { nombre -> filas.none { it.nombre.trim().equals(nombre, true) } }
                if (sugeridos.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sugeridos.take(4).forEach { s ->
                            AssistChip(onClick = { filas.add(FilaPersona(s)) }, label = { Text(s) })
                        }
                    }
                }
                if (total != null) {
                    Text(
                        "Tu parte: ${eur((total - sumaAportes).coerceAtLeast(0.0))}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Text("Grupo (opcional)", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = grupoNombre.isBlank(), onClick = { grupoNombre = "" }, label = { Text("Sin grupo") },
                    )
                    grupos.forEach { grupo ->
                        FilterChip(
                            selected = grupoNombre.equals(grupo.nombre, ignoreCase = true),
                            onClick = { grupoNombre = grupo.nombre },
                            label = { Text(grupo.nombre) },
                        )
                    }
                }
                OutlinedTextField(
                    value = grupoNombre,
                    onValueChange = { grupoNombre = it.take(40) },
                    label = { Text("Nombre del grupo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                val nombresFilas = filas.map { it.nombre.trim() }.filter { it.isNotEmpty() }.distinct()
                if (nombresFilas.isNotEmpty()) {
                    Text("¿Quién guarda el décimo?", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = custodio.isEmpty(), onClick = { custodio = "" }, label = { Text("Yo") })
                        nombresFilas.forEach { nombre ->
                            FilterChip(
                                selected = custodio.equals(nombre, true), onClick = { custodio = nombre },
                                label = { Text(nombre) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nota, onValueChange = { nota = it },
                    label = { Text("Nota (opcional)") }, modifier = Modifier.fillMaxWidth(),
                )
                if (error != null && (numero.isNotEmpty())) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = error == null,
                onClick = {
                    val nombresValidos = filas.map { it.nombre.trim() }
                    val c = custodio.takeIf { it.isNotBlank() && nombresValidos.any { n2 -> n2.equals(it, true) } }
                    onGuardar(
                        Boleto(
                            id = inicial?.id ?: java.util.UUID.randomUUID().toString(),
                            sorteo = sorteo,
                            numero = n!!,
                            importeTotal = total!!,
                            participantes = filas.map { Participante(it.nombre.trim(), it.importe.aDouble() ?: 0.0) },
                            custodio = c,
                            nota = nota.trim(),
                        ),
                        grupoNombre.trim().takeIf { it.isNotEmpty() },
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
    )
}

package es.loteria.tracker

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(applicationContext)
        Scheduler.programar(applicationContext)
        setContent { TemaLoteria { LoteriaApp() } }
    }
}

@Composable
fun TemaLoteria(contenido: @Composable () -> Unit) {
    val oscuro = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val esquema = when {
        Build.VERSION.SDK_INT >= 31 -> if (oscuro) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        oscuro -> darkColorScheme(primary = Color(0xFFFFB4AB), secondary = Color(0xFF9BD6A8))
        else -> lightColorScheme(primary = Color(0xFFB3261E), secondary = Color(0xFF2E7D4F))
    }
    MaterialTheme(colorScheme = esquema, content = contenido)
}

private fun sorteoPorDefecto(): Sorteo =
    if (LocalDateTime.now().isAfter(Sorteo.NAVIDAD.inicio.plusDays(1))) Sorteo.NINO else Sorteo.NAVIDAD

fun compartirTexto(ctx: Context, texto: String, whatsapp: Boolean) {
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, texto)
    }
    if (whatsapp) {
        try {
            ctx.startActivity(Intent(envio).setPackage("com.whatsapp"))
            return
        } catch (e: Exception) {
            Toast.makeText(ctx, "WhatsApp no está instalado: elige otra app", Toast.LENGTH_SHORT).show()
        }
    }
    ctx.startActivity(Intent.createChooser(envio, "Compartir resumen"))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoteriaApp() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val datos by Repo.datos.collectAsState()
    val vigilando by VigilanciaService.activo.collectAsState()

    var sorteo by rememberSaveable { mutableStateOf(sorteoPorDefecto()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editando by remember { mutableStateOf<Boleto?>(null) }
    var creando by remember { mutableStateOf(false) }
    var comprobando by remember { mutableStateOf(false) }
    var respuestaApi by remember { mutableStateOf<String?>(null) }
    var ordenarPorTerminacion by rememberSaveable { mutableStateOf(false) }
    var grupoFiltro by rememberSaveable { mutableStateOf<String?>(null) }
    var mostrandoBusqueda by rememberSaveable { mutableStateOf(false) }
    var busqueda by rememberSaveable { mutableStateOf("") }
    var lecturaEnCurso by remember { mutableStateOf(false) }
    var candidatosDetectados by remember { mutableStateOf<List<Int>>(emptyList()) }
    var errorLectura by remember { mutableStateOf<String?>(null) }
    var mostrandoCamara by remember { mutableStateOf(false) }
    var idLectura by remember { mutableIntStateOf(0) }

    fun leerImagen(uri: Uri, archivoTemporal: File? = null, priorizarEncuadre: Boolean = false) {
        idLectura += 1
        val lecturaActual = idLectura
        lecturaEnCurso = true
        candidatosDetectados = emptyList()
        errorLectura = null
        scope.launch {
            try {
                val candidatos = LectorNumero.reconocer(ctx, uri, priorizarEncuadre).take(5)
                if (lecturaActual == idLectura) candidatosDetectados = candidatos
                if (lecturaActual == idLectura && candidatos.isEmpty()) {
                    errorLectura = "No se encontró un número de cinco cifras. Puedes introducirlo manualmente."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("LoteriaTracker", "No se pudo reconocer el número del décimo", e)
                if (lecturaActual == idLectura) {
                    errorLectura = "No se pudo leer la imagen. Puedes probar otra o introducir el número manualmente."
                }
            } finally {
                archivoTemporal?.delete()
                if (lecturaActual == idLectura) lecturaEnCurso = false
            }
        }
    }

    val selectorImagen = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) leerImagen(uri)
    }
    val pedirPermisoCamara = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { concedido ->
        if (concedido) mostrandoCamara = true
        else errorLectura = "Sin permiso de cámara puedes elegir una foto o escribir el número manualmente."
    }

    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val boletos = datos.boletos
        .filter { it.sorteo == sorteo }
        .filter { boleto ->
            when (grupoFiltro) {
                null -> true
                "" -> boleto.grupoId == null
                else -> boleto.grupoId == grupoFiltro
            }
        }
        .let { lista ->
            if (ordenarPorTerminacion) {
                lista.sortedWith(compareBy<Boleto> { it.numero % 10 }.thenBy { it.numero })
            } else {
                lista.sortedBy { it.numero }
            }
        }
    val estado = datos.estados[sorteo.name] ?: EstadoSorteo()
    val resumen = remember(boletos, datos.resultados, datos.ajustes.retencion) {
        Cuentas.calcular(boletos, datos.resultados, datos.ajustes.retencion)
    }
    val nombresConocidos = datos.boletos.flatMap { b -> b.participantes.map { it.nombre.trim() } }
        .filter { it.isNotEmpty() }.distinct().sorted()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lotería ${sorteo.etiqueta} ${sorteo.inicio.year}") },
                actions = {
                    if (tab == 0 && boletos.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                mostrandoBusqueda = !mostrandoBusqueda
                                if (!mostrandoBusqueda) busqueda = ""
                            },
                        ) {
                            Icon(
                                imageVector = if (mostrandoBusqueda) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = if (mostrandoBusqueda) "Cerrar búsqueda" else "Buscar número",
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0, onClick = { tab = 0 }, label = { Text("Números") },
                    icon = { Icon(Icons.Default.Menu, contentDescription = null) },
                )
                NavigationBarItem(
                    selected = tab == 1, onClick = {
                        tab = 1
                        mostrandoBusqueda = false
                        busqueda = ""
                    }, label = { Text("Resumen") },
                    icon = { Icon(Icons.Default.Star, contentDescription = null) },
                )
                NavigationBarItem(
                    selected = tab == 2, onClick = {
                        tab = 2
                        mostrandoBusqueda = false
                        busqueda = ""
                    }, label = { Text("Ajustes") },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                )
            }
        },
        floatingActionButton = {
            if (tab == 0) FloatingActionButton(onClick = { creando = true }) {
                Icon(Icons.Default.Add, contentDescription = "Añadir número")
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("Sorteo", style = MaterialTheme.typography.labelMedium)
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                ) {
                    Sorteo.entries.forEach { s ->
                        FilterChip(
                            selected = s == sorteo, onClick = { sorteo = s },
                            label = { Text(s.etiqueta) }, modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("Ordenar por", style = MaterialTheme.typography.labelMedium)
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End,
                ) {
                    FilterChip(
                        selected = !ordenarPorTerminacion,
                        onClick = { ordenarPorTerminacion = false },
                        label = { Text("Número") }, modifier = Modifier.padding(start = 8.dp),
                    )
                    FilterChip(
                        selected = ordenarPorTerminacion,
                        onClick = { ordenarPorTerminacion = true },
                        label = { Text("Terminación") }, modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
            if (datos.grupos.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                ) {
                    FilterChip(
                        selected = grupoFiltro == null,
                        onClick = { grupoFiltro = null },
                        label = { Text("Todos") }, modifier = Modifier.padding(end = 8.dp),
                    )
                    datos.grupos.forEach { grupo ->
                        FilterChip(
                            selected = grupoFiltro == grupo.id,
                            onClick = { grupoFiltro = grupo.id },
                            label = { Text(grupo.nombre) }, modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    FilterChip(
                        selected = grupoFiltro == "",
                        onClick = { grupoFiltro = "" },
                        label = { Text("Sin grupo") },
                    )
                }
            }
            when (tab) {
                0 -> TabNumeros(
                    boletos = boletos, resultados = datos.resultados,
                    mostrandoBusqueda = mostrandoBusqueda, busqueda = busqueda,
                    onBusquedaCambio = { busqueda = it },
                    onEditar = { editando = it }, onBorrar = { Repo.borrarBoleto(it.id) },
                )
                1 -> TabResumen(
                    sorteo = sorteo, estado = estado, resumen = resumen, retencion = datos.ajustes.retencion,
                    vigilando = vigilando == sorteo, comprobando = comprobando,
                    onComprobar = {
                        scope.launch {
                            comprobando = true
                            try { Checker.ciclo(ctx, sorteo) } finally { comprobando = false }
                        }
                    },
                    onVigilancia = {
                        if (vigilando == sorteo) VigilanciaService.detener(ctx) else VigilanciaService.iniciar(ctx, sorteo)
                    },
                    onCompartir = { whatsapp ->
                        compartirTexto(ctx, textoResumen(sorteo, estado, resumen, datos.ajustes.retencion), whatsapp)
                    },
                )
                else -> TabAjustes(
                    sorteo = sorteo, ajustes = datos.ajustes,
                    onProbarApi = {
                        scope.launch {
                            respuestaApi = try {
                                LoteriaApi.probar(sorteo)
                            } catch (e: Exception) {
                                "Error: ${e.message ?: e.javaClass.simpleName}"
                            }
                        }
                    },
                    onReiniciar = { Repo.reiniciarResultados(sorteo) },
                )
            }
        }
    }

    if (creando || editando != null) {
        BoletoDialog(
            inicial = editando, sorteo = sorteo, nombresConocidos = nombresConocidos,
            grupos = datos.grupos, numerosExistentes = boletos.map { it.numero },
            onGuardar = { boleto, nombreGrupo ->
                val grupoId = nombreGrupo?.let(Repo::guardarGrupo)
                Repo.guardarBoleto(boleto.copy(grupoId = grupoId))
                creando = false
                editando = null
            },
            lecturaEnCurso = lecturaEnCurso,
            candidatosDetectados = candidatosDetectados,
            errorLectura = errorLectura,
            onLeerFoto = {
                errorLectura = null
                candidatosDetectados = emptyList()
                selectorImagen.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onAbrirCamara = {
                candidatosDetectados = emptyList()
                errorLectura = null
                if (!ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
                    errorLectura = "Este dispositivo no tiene cámara. Puedes elegir una foto o escribir el número manualmente."
                } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    mostrandoCamara = true
                } else {
                    pedirPermisoCamara.launch(Manifest.permission.CAMERA)
                }
            },
            onLimpiarLectura = {
                candidatosDetectados = emptyList()
                errorLectura = null
            },
            onCerrar = {
                idLectura += 1
                lecturaEnCurso = false
                creando = false
                editando = null
                candidatosDetectados = emptyList()
                errorLectura = null
            },
        )
    }

    if (mostrandoCamara) {
        LectorCamaraDialog(
            onCapturada = { archivo ->
                mostrandoCamara = false
                leerImagen(Uri.fromFile(archivo), archivo, priorizarEncuadre = true)
            },
            onCerrar = { mostrandoCamara = false },
            onCameraError = { errorLectura = it },
        )
    }

    respuestaApi?.let { texto ->
        AlertDialog(
            onDismissRequest = { respuestaApi = null },
            confirmButton = { TextButton(onClick = { respuestaApi = null }) { Text("Cerrar") } },
            title = { Text("Prueba de la fuente") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(texto) } },
        )
    }
}

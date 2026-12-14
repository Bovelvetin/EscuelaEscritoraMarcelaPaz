package com.example.escuelamarcelapaz

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import android.content.Context
import androidx.core.content.FileProvider
import java.io.File
import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------
// ESTADOS POSIBLES DE UN TICKET (gestionados por Interno)
// ---------------------------------------------------------------
enum class EstadoSolicitud(val etiqueta: String) {
    ABIERTA("Abierta"),
    EN_REVISION("En revisión"),
    RESUELTA("Resuelta")
}

// ---------------------------------------------------------------
// PRIORIDADES DE UN TICKET (clasificadas por Administrador)
// El orden define la urgencia para ordenar la bandeja del Interno.
// ---------------------------------------------------------------
enum class PrioridadSolicitud(val etiqueta: String, val nivelOrden: Int) {
    CRITICA("Crítica", 1),
    ALTA("Alta", 2),
    MEDIA("Media", 3),
    BAJA("Baja", 4),
    SIN_ASIGNAR("Sin asignar", 5)
}

// ---------------------------------------------------------------
// MODELO DE DATOS: un ticket
// ---------------------------------------------------------------
data class Solicitud(
    val numero: Int,
    val asunto: String,
    val sector: String = "",
    val fotoUri: Uri?,
    val solicitante: String,
    val fecha: String,
    val estado: EstadoSolicitud = EstadoSolicitud.ABIERTA,
    val prioridad: PrioridadSolicitud = PrioridadSolicitud.SIN_ASIGNAR,
    val respuesta: String = ""
)

// ---------------------------------------------------------------
// VIEWMODEL
// ---------------------------------------------------------------
class SolicitudesViewModel : ViewModel() {
    val solicitudes = mutableStateListOf<Solicitud>()

    fun cargarDesdeServidor() {
        viewModelScope.launch {
            try {
                val listaRemota = MicroserviciosClient.solicitudesApi.obtenerTodas()
                solicitudes.clear()
                solicitudes.addAll(
                    listaRemota.map { dto ->
                        Solicitud(
                            numero = (dto.id ?: 0L).toInt(),
                            asunto = dto.asunto,
                            sector = dto.sector,
                            fotoUri = dto.fotoUri?.let { Uri.parse(it) },
                            solicitante = dto.solicitante,
                            fecha = dto.fecha,
                            estado = try { EstadoSolicitud.valueOf(dto.estado) } catch (e: Exception) { EstadoSolicitud.ABIERTA },
                            prioridad = try { PrioridadSolicitud.valueOf(dto.prioridad) } catch (e: Exception) { PrioridadSolicitud.SIN_ASIGNAR },
                            respuesta = dto.respuesta
                        )
                    }.sortedByDescending { it.numero }
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun crear(context: Context, asunto: String, sector: String, foto: Uri?, solicitante: String) {
        viewModelScope.launch {
            try {
                val imagenBase64 = withContext(Dispatchers.IO) {
                    foto?.let { uriABase64Comprimido(context, it) }
                }
                val fecha = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale("es", "CL")).format(Date())
                val dto = SolicitudDto(
                    asunto = asunto,
                    sector = sector,
                    fotoUri = imagenBase64,
                    solicitante = solicitante,
                    fecha = fecha
                )
                val resp = MicroserviciosClient.solicitudesApi.crear(dto)
                if (resp.isSuccessful) {
                    cargarDesdeServidor()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Usado por el Interno para cambiar estado y respuesta (PUT)
    fun actualizar(numero: Int, estado: EstadoSolicitud, respuesta: String) {
        val actual = solicitudes.firstOrNull { it.numero == numero } ?: return
        viewModelScope.launch {
            try {
                val dto = SolicitudDto(
                    id = numero.toLong(),
                    asunto = actual.asunto,
                    sector = actual.sector,
                    fotoUri = actual.fotoUri?.toString(),
                    solicitante = actual.solicitante,
                    fecha = actual.fecha,
                    estado = estado.name,
                    prioridad = actual.prioridad.name,
                    respuesta = respuesta
                )
                val resp = MicroserviciosClient.solicitudesApi.actualizar(numero.toLong(), dto)
                if (resp.isSuccessful) {
                    cargarDesdeServidor()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Usado por el Administrador para clasificar la prioridad (PUT)
    fun actualizarPrioridad(numero: Int, prioridad: PrioridadSolicitud) {
        val actual = solicitudes.firstOrNull { it.numero == numero } ?: return
        viewModelScope.launch {
            try {
                val dto = SolicitudDto(
                    id = numero.toLong(),
                    asunto = actual.asunto,
                    sector = actual.sector,
                    fotoUri = actual.fotoUri?.toString(),
                    solicitante = actual.solicitante,
                    fecha = actual.fecha,
                    estado = actual.estado.name,
                    prioridad = prioridad.name,
                    respuesta = actual.respuesta
                )
                val resp = MicroserviciosClient.solicitudesApi.actualizar(numero.toLong(), dto)
                if (resp.isSuccessful) {
                    cargarDesdeServidor()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Eliminar ticket en base de datos (DELETE)
    fun eliminar(numero: Int) {
        viewModelScope.launch {
            try {
                val resp = MicroserviciosClient.solicitudesApi.eliminar(numero.toLong())
                if (resp.isSuccessful) {
                    cargarDesdeServidor()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

// ---------------------------------------------------------------
// PANTALLA PRINCIPAL DEL MÓDULO
// ---------------------------------------------------------------
@Composable
fun PantallaSolicitudes(correo: String, rol: Rol, viewModel: SolicitudesViewModel) {
    LaunchedEffect(Unit) {
        viewModel.cargarDesdeServidor()
    }
    var creando by rememberSaveable { mutableStateOf(false) }
    var seleccionada by rememberSaveable { mutableStateOf<Int?>(null) }

    // Lista filtrada y ordenada según el rol
    val visibles = when (rol) {
        Rol.DOCENTE -> viewModel.solicitudes.filter { it.solicitante == correo }
        // El Interno ve todos ordenados por prioridad (Crítica -> Alta -> Media -> Baja -> Sin asignar)
        Rol.INTERNO -> viewModel.solicitudes.sortedBy { it.prioridad.nivelOrden }
        // El Administrador ve todos poniendo primero los que faltan por clasificar
        Rol.ADMINISTRADOR -> viewModel.solicitudes.sortedBy {
            if (it.prioridad == PrioridadSolicitud.SIN_ASIGNAR) 0 else 1
        }
    }

    val ticket = visibles.firstOrNull { it.numero == seleccionada }

    val vistaActual = when {
        creando && rol == Rol.DOCENTE -> "CREAR"
        ticket != null && rol == Rol.INTERNO -> "GESTIONAR_${ticket.numero}"
        ticket != null && rol == Rol.ADMINISTRADOR -> "CLASIFICAR_${ticket.numero}"
        else -> "BANDEJA"
    }

    val context = LocalContext.current

    AnimatedContent(
        targetState = vistaActual,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "TransicionSolicitudes"
    ) { vista ->
        when {
            vista == "CREAR" -> FormularioSolicitud(
                onCancelar = { creando = false },
                onEnviar = { asunto, sector, foto ->
                    viewModel.crear(context, asunto, sector, foto, correo)
                    creando = false
                }
            )
            vista.startsWith("GESTIONAR_") && ticket != null -> GestionSolicitud(
                solicitud = ticket,
                onCancelar = { seleccionada = null },
                onGuardar = { estado, respuesta ->
                    viewModel.actualizar(ticket.numero, estado, respuesta)
                    seleccionada = null
                }
            )
            vista.startsWith("CLASIFICAR_") && ticket != null -> ClasificarPrioridadSolicitud(
                solicitud = ticket,
                onCancelar = { seleccionada = null },
                onGuardar = { nuevaPrioridad ->
                    viewModel.actualizarPrioridad(ticket.numero, nuevaPrioridad)
                    seleccionada = null
                }
            )
            else -> BandejaSolicitudes(
                solicitudes = visibles,
                rol = rol,
                onNueva = { creando = true },
                onAccionPrincipal = { seleccionada = it.numero },
                onEliminar = { viewModel.eliminar(it.numero) }
            )
        }
    }
}

// ---------------------------------------------------------------
// BANDEJA: lista de tickets
// ---------------------------------------------------------------
@Composable
private fun BandejaSolicitudes(
    solicitudes: List<Solicitud>,
    rol: Rol,
    onNueva: () -> Unit,
    onAccionPrincipal: (Solicitud) -> Unit,
    onEliminar: (Solicitud) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        if (rol == Rol.DOCENTE) {
            Button(
                onClick = onNueva,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("Nueva solicitud")
            }
            Spacer(Modifier.height(16.dp))
        }

        if (solicitudes.isEmpty()) {
            Text(
                when (rol) {
                    Rol.DOCENTE -> "Aún no has creado solicitudes."
                    Rol.INTERNO -> "No hay solicitudes pendientes."
                    Rol.ADMINISTRADOR -> "No hay tickets registrados para clasificar."
                }
            )
        } else {
            val encabezado = when (rol) {
                Rol.DOCENTE -> "Mis solicitudes (${solicitudes.size})"
                Rol.INTERNO -> {
                    val pendientes = solicitudes.count { it.estado != EstadoSolicitud.RESUELTA }
                    "Solicitudes: ${solicitudes.size} (pendientes: $pendientes)"
                }
                Rol.ADMINISTRADOR -> {
                    val sinClasificar = solicitudes.count { it.prioridad == PrioridadSolicitud.SIN_ASIGNAR }
                    "Total tickets: ${solicitudes.size} (sin clasificar: $sinClasificar)"
                }
            }
            Text(encabezado, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(solicitudes, key = { it.numero }) { solicitud ->
                    TarjetaSolicitud(
                        solicitud = solicitud,
                        modifier = Modifier.animateItem(),
                        textoAccionPrincipal = when (rol) {
                            Rol.INTERNO -> "Gestionar"
                            Rol.ADMINISTRADOR -> "Clasificar prioridad"
                            Rol.DOCENTE -> null
                        },
                        onAccionPrincipal = if (rol != Rol.DOCENTE) {
                            { onAccionPrincipal(solicitud) }
                        } else null,
                        onEliminar = if (rol == Rol.DOCENTE && solicitud.estado == EstadoSolicitud.ABIERTA) {
                            { onEliminar(solicitud) }
                        } else null
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------
// TARJETA DE TICKET
// ---------------------------------------------------------------
@Composable
private fun TarjetaSolicitud(
    solicitud: Solicitud,
    textoAccionPrincipal: String?,
    onAccionPrincipal: (() -> Unit)?,
    onEliminar: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colorEstadoAnimado by animateColorAsState(
        targetValue = colorEstado(solicitud.estado),
        label = "ColorEstado"
    )
    val colorPrioridadAnimado by animateColorAsState(
        targetValue = colorPrioridad(solicitud.prioridad),
        label = "ColorPrioridad"
    )

    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ticket #${solicitud.numero}", style = MaterialTheme.typography.titleSmall)
                Text(
                    solicitud.estado.etiqueta,
                    color = colorEstadoAnimado,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Prioridad: ${solicitud.prioridad.etiqueta}",
                color = colorPrioridadAnimado,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(solicitud.asunto, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "${solicitud.fecha} · ${solicitud.solicitante}",
                style = MaterialTheme.typography.bodySmall
            )
            if (solicitud.sector.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Sector: ${solicitud.sector}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            solicitud.fotoUri?.let { uri ->
                Spacer(Modifier.height(8.dp))
                ImagenDesdeUri(
                    uri = uri,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }

            if (solicitud.respuesta.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("Respuesta del equipo:", style = MaterialTheme.typography.labelLarge)
                Text(solicitud.respuesta, style = MaterialTheme.typography.bodyMedium)
            }

            Row {
                if (onAccionPrincipal != null && textoAccionPrincipal != null) {
                    TextButton(onClick = onAccionPrincipal) { Text(textoAccionPrincipal) }
                }
                onEliminar?.let { TextButton(onClick = it) { Text("Eliminar") } }
            }
        }
    }
}

@Composable
private fun colorEstado(estado: EstadoSolicitud): Color = when (estado) {
    EstadoSolicitud.ABIERTA -> MaterialTheme.colorScheme.error
    EstadoSolicitud.EN_REVISION -> MaterialTheme.colorScheme.primary
    EstadoSolicitud.RESUELTA -> MaterialTheme.colorScheme.tertiary
}

@Composable
private fun colorPrioridad(prioridad: PrioridadSolicitud): Color = when (prioridad) {
    PrioridadSolicitud.CRITICA -> MaterialTheme.colorScheme.error
    PrioridadSolicitud.ALTA -> Color(0xFFD84315)
    PrioridadSolicitud.MEDIA -> MaterialTheme.colorScheme.primary
    PrioridadSolicitud.BAJA -> MaterialTheme.colorScheme.tertiary
    PrioridadSolicitud.SIN_ASIGNAR -> MaterialTheme.colorScheme.outline
}

// ---------------------------------------------------------------
// PANTALLA DE CLASIFICACIÓN (solo Administrador)
// ---------------------------------------------------------------
@Composable
private fun ClasificarPrioridadSolicitud(
    solicitud: Solicitud,
    onCancelar: () -> Unit,
    onGuardar: (PrioridadSolicitud) -> Unit
) {
    var prioridadSeleccionada by rememberSaveable { mutableStateOf(solicitud.prioridad) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Clasificar Ticket #${solicitud.numero}", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))

        Text(solicitud.asunto, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            "${solicitud.fecha} · ${solicitud.solicitante}",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Estado actual: ${solicitud.estado.etiqueta}",
            style = MaterialTheme.typography.labelLarge,
            color = colorEstado(solicitud.estado)
        )
        if (solicitud.sector.isNotBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Sector: ${solicitud.sector}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
    }

        solicitud.fotoUri?.let { uri ->
            Spacer(Modifier.height(8.dp))
            ImagenDesdeUri(
                uri = uri,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }

        Spacer(Modifier.height(16.dp))
        Text("Selecciona el nivel de prioridad:", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))

        PrioridadSolicitud.values().forEach { opcion ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = prioridadSeleccionada == opcion,
                    onClick = { prioridadSeleccionada = opcion }
                )
                Text(
                    text = opcion.etiqueta,
                    color = colorPrioridad(opcion),
                    fontWeight = if (prioridadSeleccionada == opcion) FontWeight.Bold else FontWeight.Normal
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancelar, modifier = Modifier.weight(1f)) {
                Text("Cancelar")
            }
            Button(
                onClick = { onGuardar(prioridadSeleccionada) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("Guardar prioridad")
            }
        }
    }
}

// ---------------------------------------------------------------
// GESTIÓN (solo Interno)
// ---------------------------------------------------------------
@Composable
private fun GestionSolicitud(
    solicitud: Solicitud,
    onCancelar: () -> Unit,
    onGuardar: (EstadoSolicitud, String) -> Unit
) {
    var estado by rememberSaveable { mutableStateOf(solicitud.estado) }
    var respuesta by rememberSaveable { mutableStateOf(solicitud.respuesta) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Ticket #${solicitud.numero}", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            "Prioridad asignada: ${solicitud.prioridad.etiqueta}",
            color = colorPrioridad(solicitud.prioridad),
            style = MaterialTheme.typography.titleSmall
        )
        Spacer(Modifier.height(8.dp))

        Text(solicitud.asunto, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            "${solicitud.fecha} · ${solicitud.solicitante}",
            style = MaterialTheme.typography.bodySmall
        )
        if (solicitud.sector.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Sector: ${solicitud.sector}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        solicitud.fotoUri?.let { uri ->
            Spacer(Modifier.height(8.dp))
            ImagenDesdeUri(
                uri = uri,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }

        Spacer(Modifier.height(16.dp))
        Text("Estado", style = MaterialTheme.typography.titleMedium)
        EstadoSolicitud.values().forEach { opcion ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = estado == opcion, onClick = { estado = opcion })
                Text(opcion.etiqueta)
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = respuesta,
            onValueChange = { respuesta = it },
            label = { Text("Respuesta o comentario") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancelar, modifier = Modifier.weight(1f)) {
                Text("Cancelar")
            }
            Button(
                onClick = { onGuardar(estado, respuesta.trim()) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("Guardar")
            }
        }
    }
}

// ---------------------------------------------------------------
// FORMULARIO (solo Docente)
// ---------------------------------------------------------------
@Composable
private fun FormularioSolicitud(
    onCancelar: () -> Unit,
    onEnviar: (asunto: String, sector: String, foto: Uri?) -> Unit
) {
    val context = LocalContext.current
    val opcionesSector = listOf("Baño", "Salones", "Otro...")

    var asunto by rememberSaveable { mutableStateOf("") }
    var sectorSeleccionado by rememberSaveable { mutableStateOf(opcionesSector.first()) }
    var sectorOtro by rememberSaveable { mutableStateOf("") }
    var foto by rememberSaveable { mutableStateOf<Uri?>(null) }
    var uriTemporalCamara by rememberSaveable { mutableStateOf<Uri?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val selectorFoto = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) foto = uri
    }

    val lanzadorCamara = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { exito ->
        if (exito && uriTemporalCamara != null) {
            foto = uriTemporalCamara
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Nueva solicitud", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = asunto,
            onValueChange = {
                if (it.length <= 100) asunto = it
                error = null
            },
            label = { Text("Asunto") },
            supportingText = { Text("${asunto.length}/100") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        Text("Sector", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))

        opcionesSector.forEach { opcion ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = sectorSeleccionado == opcion,
                    onClick = {
                        sectorSeleccionado = opcion
                        error = null
                    }
                )
                Text(opcion)
            }
        }

        AnimatedVisibility(
            visible = sectorSeleccionado == "Otro...",
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sectorOtro,
                    onValueChange = {
                        if (it.length <= 60) sectorOtro = it
                        error = null
                    },
                    label = { Text("Especifica el sector") },
                    supportingText = { Text("${sectorOtro.length}/60") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text("Foto (opcional)", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    selectorFoto.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Galería")
            }

            OutlinedButton(
                onClick = {
                    val nuevaUri = crearUriTemporalCamara(context)
                    uriTemporalCamara = nuevaUri
                    lanzadorCamara.launch(nuevaUri)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Tomar foto")
            }
        }

        AnimatedVisibility(
            visible = foto != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            foto?.let { uri ->
                Column {
                    Spacer(Modifier.height(8.dp))
                    ImagenDesdeUri(
                        uri = uri,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    TextButton(onClick = { foto = null }) { Text("Quitar foto") }
                }
            }
        }

        AnimatedVisibility(
            visible = error != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            error?.let {
                Column {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancelar, modifier = Modifier.weight(1f)) {
                Text("Cancelar")
            }
            Button(
                onClick = {
                    when {
                        asunto.isBlank() -> {
                            error = "Escribe el asunto de la solicitud"
                        }
                        sectorSeleccionado == "Otro..." && sectorOtro.isBlank() -> {
                            error = "Especifica el sector de la solicitud"
                        }
                        else -> {
                            val sectorFinal = if (sectorSeleccionado == "Otro...") {
                                sectorOtro.trim()
                            } else {
                                sectorSeleccionado
                            }
                            onEnviar(asunto.trim(), sectorFinal, foto)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text("Enviar")
            }
        }
    }
}

private fun crearUriTemporalCamara(context: Context): Uri {
    val archivoTemporal = File.createTempFile("ticket_", ".jpg", context.cacheDir)
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        archivoTemporal
    )
}

// ---------------------------------------------------------------
// IMAGEN DESDE UN URI
// ---------------------------------------------------------------
@Composable
private fun ImagenDesdeUri(
    uri: Uri,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val textoUri = uri.toString()

    val imageBitmapState = produceState<ImageBitmap?>(initialValue = null, key1 = textoUri) {
        value = withContext(Dispatchers.IO) {
            try {
                if (textoUri.startsWith("data:image")) {
                    val base64Puro = textoUri.substringAfter("base64,")
                    val bytes = Base64.decode(base64Puro, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    imageBitmapState.value?.let { bitmap ->
        Image(
            bitmap = bitmap,
            contentDescription = "Foto de la solicitud",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

private fun uriABase64Comprimido(context: Context, uri: Uri): String? {
    return try {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val bitmapOriginal = stream.use { BitmapFactory.decodeStream(it) } ?: return null

        val maxLado = 800
        val ancho = bitmapOriginal.width
        val alto = bitmapOriginal.height
        val bitmapFinal = if (ancho > maxLado || alto > maxLado) {
            val escala = maxLado.toFloat() / maxOf(ancho, alto)
            Bitmap.createScaledBitmap(
                bitmapOriginal,
                (ancho * escala).toInt(),
                (alto * escala).toInt(),
                true
            )
        } else {
            bitmapOriginal
        }

        val salida = ByteArrayOutputStream()
        bitmapFinal.compress(Bitmap.CompressFormat.JPEG, 70, salida)
        val bytes = salida.toByteArray()

        if (bitmapFinal != bitmapOriginal) bitmapFinal.recycle()
        bitmapOriginal.recycle()

        "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
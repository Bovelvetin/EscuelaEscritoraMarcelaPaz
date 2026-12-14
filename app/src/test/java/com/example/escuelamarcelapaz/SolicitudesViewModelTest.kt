package com.example.escuelamarcelapaz

import android.content.Context
import io.mockk.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

class SolicitudesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var apiMock: SolicitudesApiService
    private lateinit var viewModel: SolicitudesViewModel

    @Before
    fun setUp() {
        apiMock = mockk()
        mockkObject(MicroserviciosClient)
        every { MicroserviciosClient.solicitudesApi } returns apiMock
        viewModel = SolicitudesViewModel()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `cargarDesdeServidor mapea DTOs y ordena descendente por numero`() {
        val remotos = listOf(
            SolicitudDto(1L, "Proyector dañado", "Baño", null, "doc@escuela.cl", "01-12-2026", "ABIERTA", "ALTA", ""),
            SolicitudDto(5L, "Sin internet sala 3", "Baño", null, "doc@escuela.cl", "01-12-2026", "RESUELTA", "CRITICA", "Listo")
        )
        coEvery { apiMock.obtenerTodas() } returns remotos

        viewModel.cargarDesdeServidor()

        assertEquals(2, viewModel.solicitudes.size)
        assertEquals(5, viewModel.solicitudes[0].numero)
        assertEquals(EstadoSolicitud.RESUELTA, viewModel.solicitudes[0].estado)
        assertEquals(PrioridadSolicitud.CRITICA, viewModel.solicitudes[0].prioridad)
        assertEquals("Listo", viewModel.solicitudes[0].respuesta)
        assertEquals(1, viewModel.solicitudes[1].numero)
    }

    @Test
    fun `cargarDesdeServidor usa valores por defecto ante enums desconocidos`() {
        val remotos = listOf(
            SolicitudDto(10L, "Asunto", "Sector", null, "doc@escuela.cl", "01-12-2026", "DESCONOCIDO", "INVALIDA", "")
        )
        coEvery { apiMock.obtenerTodas() } returns remotos

        viewModel.cargarDesdeServidor()

        assertEquals(EstadoSolicitud.ABIERTA, viewModel.solicitudes[0].estado)
        assertEquals(PrioridadSolicitud.SIN_ASIGNAR, viewModel.solicitudes[0].prioridad)
    }

    @Test
    fun `crear envia POST y recarga lista desde servidor`() {
        val contextMock = mockk<Context>(relaxed = true)
        val creada = SolicitudDto(3L, "Falla impresora", "Salones", null, "ana@escuela.cl", "01-12-2026", "ABIERTA", "SIN_ASIGNAR", "")
        coEvery { apiMock.crear(any()) } returns Response.success(creada)
        coEvery { apiMock.obtenerTodas() } returns listOf(creada)

        viewModel.crear(contextMock, "Falla impresora", "Salones", null, "ana@escuela.cl")

        assertEquals(1, viewModel.solicitudes.size)
        assertEquals("Falla impresora", viewModel.solicitudes[0].asunto)
        coVerify(exactly = 1) { apiMock.crear(any()) }
        coVerify(exactly = 1) { apiMock.obtenerTodas() }
    }

    @Test
    fun `actualizar modifica estado y respuesta via PUT y recarga`() {
        val inicial = SolicitudDto(7L, "PC no enciende", "Salones", null, "ana@escuela.cl", "01-12-2026", "ABIERTA", "MEDIA", "")
        val actualizada = inicial.copy(estado = "RESUELTA", respuesta = "Fuente cambiada")

        coEvery { apiMock.obtenerTodas() } returnsMany listOf(listOf(inicial), listOf(actualizada))
        coEvery { apiMock.actualizar(7L, any()) } returns Response.success(actualizada)

        viewModel.cargarDesdeServidor()
        viewModel.actualizar(7, EstadoSolicitud.RESUELTA, "Fuente cambiada")

        assertEquals(EstadoSolicitud.RESUELTA, viewModel.solicitudes[0].estado)
        assertEquals("Fuente cambiada", viewModel.solicitudes[0].respuesta)
        coVerify {
            apiMock.actualizar(
                7L,
                match { it.estado == "RESUELTA" && it.respuesta == "Fuente cambiada" }
            )
        }
    }

    @Test
    fun `actualizar ignora si el numero de ticket no existe`() {
        viewModel.actualizar(999, EstadoSolicitud.EN_REVISION, "Prueba")

        coVerify(exactly = 0) { apiMock.actualizar(any(), any()) }
    }

    @Test
    fun `actualizarPrioridad clasifica prioridad via PUT y recarga`() {
        val inicial = SolicitudDto(4L, "Gotera en techo", "Baño", null, "ana@escuela.cl", "01-12-2026", "ABIERTA", "SIN_ASIGNAR", "")
        val clasificada = inicial.copy(prioridad = "CRITICA")

        coEvery { apiMock.obtenerTodas() } returnsMany listOf(listOf(inicial), listOf(clasificada))
        coEvery { apiMock.actualizar(4L, any()) } returns Response.success(clasificada)

        viewModel.cargarDesdeServidor()
        viewModel.actualizarPrioridad(4, PrioridadSolicitud.CRITICA)

        assertEquals(PrioridadSolicitud.CRITICA, viewModel.solicitudes[0].prioridad)
        coVerify {
            apiMock.actualizar(4L, match { it.prioridad == "CRITICA" })
        }
    }

    @Test
    fun `eliminar envia DELETE y actualiza lista`() {
        val ticket = SolicitudDto(8L, "Borrador", "Salones", null, "ana@escuela.cl", "01-12-2026", "ABIERTA", "SIN_ASIGNAR", "")
        coEvery { apiMock.obtenerTodas() } returnsMany listOf(listOf(ticket), emptyList())
        coEvery { apiMock.eliminar(8L) } returns Response.success(Unit)

        viewModel.cargarDesdeServidor()
        assertEquals(1, viewModel.solicitudes.size)

        viewModel.eliminar(8)
        assertTrue(viewModel.solicitudes.isEmpty())
        coVerify(exactly = 1) { apiMock.eliminar(8L) }
    }
}
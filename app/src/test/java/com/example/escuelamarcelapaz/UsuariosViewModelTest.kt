package com.example.escuelamarcelapaz

import io.mockk.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

class UsuariosViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var apiMock: UsuariosApiService
    private lateinit var viewModel: UsuariosViewModel

    @Before
    fun setUp() {
        apiMock = mockk()
        mockkObject(MicroserviciosClient)
        every { MicroserviciosClient.usuariosApi } returns apiMock
        viewModel = UsuariosViewModel()
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `registrar exitoso retorna null y normaliza correo`() {
        coEvery { apiMock.registrar(any()) } returns Response.success(
            UsuarioDto(1L, "Ana Pérez", "ana@escuela.cl", "", "DOCENTE")
        )

        var resultado: String? = "inicial"
        viewModel.registrar("  Ana Pérez ", " ANA@ESCUELA.CL ", "123456", Rol.DOCENTE) {
            resultado = it
        }

        assertNull(resultado)
        coVerify {
            apiMock.registrar(
                UsuarioDto(
                    nombre = "Ana Pérez",
                    correo = "ana@escuela.cl",
                    contrasena = "123456",
                    rol = "DOCENTE"
                )
            )
        }
    }

    @Test
    fun `registrar con correo duplicado 409 retorna mensaje de conflicto`() {
        val respuesta409 = mockk<Response<UsuarioDto>> {
            every { isSuccessful } returns false
            every { code() } returns 409
        }
        coEvery { apiMock.registrar(any()) } returns respuesta409

        var resultado: String? = null
        viewModel.registrar("Ana", "ana@escuela.cl", "123456", Rol.DOCENTE) {
            resultado = it
        }

        assertEquals("Ya existe una cuenta con ese correo", resultado)
    }

    @Test
    fun `registrar con error 500 retorna codigo de error`() {
        val respuesta500 = mockk<Response<UsuarioDto>> {
            every { isSuccessful } returns false
            every { code() } returns 500
        }
        coEvery { apiMock.registrar(any()) } returns respuesta500

        var resultado: String? = null
        viewModel.registrar("Ana", "ana@escuela.cl", "123456", Rol.DOCENTE) {
            resultado = it
        }

        assertEquals("Error al registrar usuario (500)", resultado)
    }

    @Test
    fun `registrar sin conexion retorna mensaje de puerto 8081`() {
        coEvery { apiMock.registrar(any()) } throws RuntimeException("Timeout")

        var resultado: String? = null
        viewModel.registrar("Ana", "ana@escuela.cl", "123456", Rol.DOCENTE) {
            resultado = it
        }

        assertEquals("Sin conexión con el servidor de usuarios (puerto 8081)", resultado)
    }

    @Test
    fun `iniciarSesion exitoso actualiza usuarioActual y retorna null`() {
        coEvery { apiMock.login(any()) } returns Response.success(
            UsuarioDto(2L, "Carlos Admin", "admin@escuela.cl", "", "ADMINISTRADOR")
        )

        var resultado: String? = "inicial"
        viewModel.iniciarSesion("ADMIN@ESCUELA.CL", "123456") {
            resultado = it
        }

        assertNull(resultado)
        assertNotNull(viewModel.usuarioActual)
        assertEquals("Carlos Admin", viewModel.usuarioActual?.nombre)
        assertEquals(Rol.ADMINISTRADOR, viewModel.usuarioActual?.rol)
    }

    @Test
    fun `iniciarSesion con rol desconocido asigna DOCENTE por defecto`() {
        coEvery { apiMock.login(any()) } returns Response.success(
            UsuarioDto(3L, "Usuario X", "x@escuela.cl", "", "ROL_INEXISTENTE")
        )

        viewModel.iniciarSesion("x@escuela.cl", "123456") {}

        assertEquals(Rol.DOCENTE, viewModel.usuarioActual?.rol)
    }

    @Test
    fun `iniciarSesion con credenciales invalidas retorna error y mantiene usuarioActual nulo`() {
        val respuesta401 = mockk<Response<UsuarioDto>> {
            every { isSuccessful } returns false
            every { code() } returns 401
        }
        coEvery { apiMock.login(any()) } returns respuesta401

        var resultado: String? = null
        viewModel.iniciarSesion("mal@escuela.cl", "wrong") {
            resultado = it
        }

        assertEquals("Correo o contraseña incorrectos", resultado)
        assertNull(viewModel.usuarioActual)
    }

    @Test
    fun `iniciarSesion sin conexion retorna error de red`() {
        coEvery { apiMock.login(any()) } throws RuntimeException("Connection refused")

        var resultado: String? = null
        viewModel.iniciarSesion("ana@escuela.cl", "123456") {
            resultado = it
        }

        assertEquals("Sin conexión con el servidor de usuarios (puerto 8081)", resultado)
    }

    @Test
    fun `cerrarSesion limpia usuarioActual`() {
        coEvery { apiMock.login(any()) } returns Response.success(
            UsuarioDto(1L, "Ana", "ana@escuela.cl", "", "DOCENTE")
        )
        viewModel.iniciarSesion("ana@escuela.cl", "123456") {}
        assertNotNull(viewModel.usuarioActual)

        viewModel.cerrarSesion()
        assertNull(viewModel.usuarioActual)
    }
}
package com.example.escuelamarcelapaz

import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

// DTOs para Usuarios (Puerto 8081)
data class UsuarioDto(
    val id: Long? = null,
    val nombre: String,
    val correo: String,
    @SerializedName("password") val contrasena: String = "",
    val rol: String
)

data class LoginDto(
    val correo: String,
    @SerializedName("password") val contrasena: String
)

// DTO para Solicitudes (Puerto 8082)
data class SolicitudDto(
    val id: Long? = null,
    val asunto: String,
    val fotoUri: String? = null,
    val solicitante: String,
    val fecha: String,
    val estado: String = "ABIERTA",
    val prioridad: String = "SIN_ASIGNAR",
    val respuesta: String = ""
)

interface UsuariosApiService {
    @POST("api/usuarios/registro")
    suspend fun registrar(@Body usuario: UsuarioDto): Response<UsuarioDto>

    @POST("api/usuarios/login")
    suspend fun login(@Body credenciales: LoginDto): Response<UsuarioDto>
}

interface SolicitudesApiService {
    @GET("api/solicitudes")
    suspend fun obtenerTodas(): List<SolicitudDto>

    @POST("api/solicitudes")
    suspend fun crear(@Body solicitud: SolicitudDto): Response<SolicitudDto>

    @PUT("api/solicitudes/{id}")
    suspend fun actualizar(@Path("id") id: Long, @Body solicitud: SolicitudDto): Response<SolicitudDto>

    @DELETE("api/solicitudes/{id}")
    suspend fun eliminar(@Path("id") id: Long): Response<Unit>
}

object MicroserviciosClient {
    // 10.0.2.2 apunta al localhost de tu PC desde el emulador de Android
    private const val URL_USUARIOS = "http://192.168.18.104:8081/"
    private const val URL_SOLICITUDES = "http://192.168.18.104:8082/"

    val usuariosApi: UsuariosApiService by lazy {
        Retrofit.Builder()
            .baseUrl(URL_USUARIOS)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(UsuariosApiService::class.java)
    }

    val solicitudesApi: SolicitudesApiService by lazy {
        Retrofit.Builder()
            .baseUrl(URL_SOLICITUDES)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SolicitudesApiService::class.java)
    }
}
package com.example.escuelamarcelapaz

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

data class Usuario(
    val nombre: String,
    val correo: String,
    val contrasena: String,
    val rol: Rol
)

class UsuariosViewModel : ViewModel() {
    var usuarioActual by mutableStateOf<Usuario?>(null)
        private set

    fun cerrarSesion() {
        usuarioActual = null
    }

    fun registrar(
        nombre: String,
        correo: String,
        contrasena: String,
        rol: Rol,
        onResultado: (String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val dto = UsuarioDto(
                    nombre = nombre.trim(),
                    correo = correo.trim().lowercase(),
                    contrasena = contrasena,
                    rol = rol.name
                )
                val respuesta = MicroserviciosClient.usuariosApi.registrar(dto)
                if (respuesta.isSuccessful) {
                    onResultado(null)
                } else if (respuesta.code() == 409) {
                    onResultado("Ya existe una cuenta con ese correo")
                } else {
                    onResultado("Error al registrar usuario (${respuesta.code()})")
                }
            } catch (e: Exception) {
                onResultado("Sin conexión con el servidor de usuarios (puerto 8081)")
            }
        }
    }

    fun iniciarSesion(
        correo: String,
        contrasena: String,
        onResultado: (String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val respuesta = MicroserviciosClient.usuariosApi.login(
                    LoginDto(correo.trim().lowercase(), contrasena)
                )
                if (respuesta.isSuccessful && respuesta.body() != null) {
                    val body = respuesta.body()!!
                    val rolEnum = try {
                        Rol.valueOf(body.rol)
                    } catch (e: Exception) {
                        Rol.DOCENTE
                    }
                    usuarioActual = Usuario(body.nombre, body.correo, "", rolEnum)
                    onResultado(null)
                } else {
                    onResultado("Correo o contraseña incorrectos")
                }
            } catch (e: Exception) {
                onResultado("Sin conexión con el servidor de usuarios (puerto 8081)")
            }
        }
    }
}
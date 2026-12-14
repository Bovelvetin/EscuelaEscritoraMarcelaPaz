# Sistema de Gestión de Incidencias — Escuela Marcela Paz

Aplicación móvil nativa en Android conectada a una arquitectura cliente-servidor en la nube para reportar, clasificar y resolver incidencias de mantenimiento dentro de la **Escuela Marcela Paz**.

---

##  Integrantes del Equipo

* **Cristóbal Roberto Rivera Marabolí** — Usuario GitHub: `@Bovelvetin`
* **Maximiliano Nicolás Jiménez Lobos** — Usuario GitHub: `@Molotov-1`

---

##  Funcionalidades Principales

* **Autenticación y Control de Roles:** Registro e inicio de sesión con tres perfiles diferenciados (**Docente**, **Administrador** e **Interno**) y contraseñas encriptadas mediante `bcrypt`.
* **Creación de Tickets con Sector:** El perfil **Docente** puede reportar incidencias indicando el asunto, seleccionando el sector afectado (**Baño**, **Salones** u **Otro...** con campo de especificación personalizada) y adjuntando evidencia visual.
* **Captura y Sincronización Multidispositivo de Fotos:** Soporte para selección desde **Galería** o captura directa con la **Cámara nativa** (`FileProvider`). Las imágenes se redimensionan a un máximo de `800 px`, se comprimen en formato JPEG (`70 %`) y se codifican en Base64 para visualizarse desde cualquier teléfono sin depender del almacenamiento local.
* **Clasificación de Prioridad:** El perfil **Administrador** visualiza todos los tickets en tiempo real y asigna su nivel de urgencia (*Baja*, *Media*, *Alta* o *Crítica*).
* **Resolución y Trazabilidad:** El personal **Interno** revisa los detalles y fotografías de cada incidencia, redacta la respuesta técnica y actualiza el estado (*Abierta*, *En revisión*, *Resuelta*).
* **Distribución por APK y Código QR:** Instalador `.apk` disponible en **GitHub Releases** accesible mediante código QR estático.

---

##  Endpoints Utilizados

### 1. API REST Propia (Node.js + Express en Render)
**URL Base:** `https://escuela-marcela-paz-api.onrender.com`

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `POST` | `/api/usuarios/registro` | Registra un nuevo usuario en PostgreSQL encriptando su contraseña con `bcrypt`. |
| `POST` | `/api/usuarios/login` | Valida credenciales y retorna los datos del usuario junto con su rol asignado. |
| `GET` | `/api/solicitudes` | Obtiene el listado completo de tickets registrados en la base de datos. |
| `POST` | `/api/solicitudes` | Crea una nueva solicitud con asunto, sector, imagen Base64, solicitante y fecha. |
| `PUT` | `/api/solicitudes/:id` | Actualiza el estado, la prioridad o la respuesta técnica de una solicitud existente. |
| `DELETE` | `/api/solicitudes/:id` | Elimina una solicitud según su identificador. |

### 2. Servicios Externos e Infraestructura Cloud
* **Render:** Alojamiento y despliegue continuo del backend en Node.js/Express.
* **Neon (PostgreSQL):** Base de datos relacional en la nube donde persisten las tablas `usuarios` y `solicitudes`.
* **GitHub Releases:** Alojamiento de binarios `.apk` para distribución directa mediante enlace y código QR.

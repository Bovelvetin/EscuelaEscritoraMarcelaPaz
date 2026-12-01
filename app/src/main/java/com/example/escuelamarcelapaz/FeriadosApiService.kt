package com.example.escuelamarcelapaz

import retrofit2.http.GET

interface FeriadosApiService {
    @GET("api/v3/NextPublicHolidays/CL")
    suspend fun obtenerProximosFeriados(): List<Feriado>
}
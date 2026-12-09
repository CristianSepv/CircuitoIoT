package com.proyecto.circuitoiot.data

// Usuario guardado en /usuarios
data class Usuario(
    val rut: String = "",
    val nombre: String = "",
    val apellido: String = "",
    val correo: String = "",
    val cargo: String = "",
    val passHash: String = "",
    val salt: String = ""
)

// Acción guardada en /acciones
data class Accion(
    val fecha: String = "",
    val hora: String = "",
    val usuario: String = "",
    val accion: String = "",
    val distancia: Long = -1,
    val timestamp: Long = 0
)

// Contadores guardados en /estadisticas
data class Estadisticas(
    val activaciones: Long = 0,
    val desactivaciones: Long = 0,
    val obstaculos: Long = 0,
    val distanciaTotal: Long = 0
)

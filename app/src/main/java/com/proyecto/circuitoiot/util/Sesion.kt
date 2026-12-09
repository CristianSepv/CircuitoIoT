package com.proyecto.circuitoiot.util

import android.content.Context

// Guarda el usuario logueado en el teléfono
object Sesion {
    private const val PREFS = "sesion"

    fun iniciar(context: Context, rut: String, nombre: String, apellido: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("rut", rut)
            .putString("nombre", nombre)
            .putString("apellido", apellido)
            .apply()
    }

    fun rut(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("rut", null)

    fun nombreCompleto(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return "${p.getString("nombre", "")} ${p.getString("apellido", "")}".trim()
    }

    fun cerrar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}

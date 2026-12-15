package com.proyecto.circuitoiot

import android.app.Application
import com.google.firebase.database.FirebaseDatabase

// Configuración al iniciar la app
class CircuitoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Guarda los datos en el teléfono y envía los cambios pendientes al recuperar la conexión
        val db = FirebaseDatabase.getInstance()
        db.setPersistenceEnabled(true)
        db.reference.child("circuito").keepSynced(true)
        db.reference.child("estadisticas").keepSynced(true)
    }
}

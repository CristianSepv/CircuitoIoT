package com.proyecto.circuitoiot.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase

// Referencias a la base de datos de Firebase
object Fb {
    val db: DatabaseReference get() = FirebaseDatabase.getInstance().reference

    val usuarios get() = db.child("usuarios")
    val circuito get() = db.child("circuito")
    val acciones get() = db.child("acciones")
    val estadisticas get() = db.child("estadisticas")

    // Inicia sesión anónima en Firebase para poder leer y escribir
    fun asegurarAuth(onOk: () -> Unit, onError: (String) -> Unit) {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) {
            onOk(); return
        }
        auth.signInAnonymously()
            .addOnSuccessListener { onOk() }
            .addOnFailureListener { onError(it.message ?: "Error de autenticación con Firebase") }
    }
}

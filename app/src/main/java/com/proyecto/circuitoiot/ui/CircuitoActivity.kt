package com.proyecto.circuitoiot.ui

import android.os.Bundle
import androidx.core.content.ContextCompat
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.proyecto.circuitoiot.R
import com.proyecto.circuitoiot.data.Fb
import com.proyecto.circuitoiot.databinding.ActivityCircuitoBinding
import com.proyecto.circuitoiot.util.Seguridad
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CircuitoActivity : BaseActivity() {

    private lateinit var b: ActivityCircuitoBinding
    private var estadoActual = false
    private var listener: ValueEventListener? = null
    private var conectado = false
    private var listenerConexion: ValueEventListener? = null
    private val refConexion get() = FirebaseDatabase.getInstance().getReference(".info/connected")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!haySesion()) return
        b = ActivityCircuitoBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.tvNombre.text = nombreActual
        b.btnActivar.setOnClickListener { cambiarEstado(true) }
        b.btnDesactivar.setOnClickListener { cambiarEstado(false) }
        b.btnVolver.setOnClickListener { finish() }

        escucharCircuito()
        escucharConexion()
    }

    // Muestra si hay conexión con Firebase
    private fun escucharConexion() {
        listenerConexion = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                conectado = s.getValue(Boolean::class.java) ?: false
                b.tvConexion.text = if (conectado) "Conexión: en línea" else "Conexión: sin conexión (se sincroniza al volver)"
                b.tvConexion.setTextColor(ContextCompat.getColor(this@CircuitoActivity,
                    if (conectado) R.color.verde else R.color.rojo))
            }
            override fun onCancelled(e: DatabaseError) {}
        }
        refConexion.addValueEventListener(listenerConexion!!)
    }

    // Escucha el estado en tiempo real
    private fun escucharCircuito() {
        listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                estadoActual = s.child("estado").getValue(Boolean::class.java) ?: false
                val dist = s.child("distancia").getValue(Long::class.java)
                b.tvEstado.text = if (estadoActual) "Estado: ACTIVADO" else "Estado: DESACTIVADO"
                b.tvEstado.setTextColor(ContextCompat.getColor(this@CircuitoActivity,
                    if (estadoActual) R.color.verde else R.color.rojo))
                b.tvDistancia.text = when {
                    !estadoActual -> "Sensor: en espera"
                    dist == null || dist < 0 -> "Sensor: sin lectura"
                    else -> "Sensor: $dist cm"
                }
            }
            override fun onCancelled(e: DatabaseError) = toast("Error: ${e.message}")
        }
        Fb.asegurarAuth({ Fb.circuito.addValueEventListener(listener!!) }, { toast(it) })
    }

    // Activa o desactiva el circuito y registra la acción
    private fun cambiarEstado(activar: Boolean) {
        if (activar == estadoActual) {
            toast(if (activar) "El circuito ya está activado" else "El circuito ya está desactivado")
            return
        }
        val ahora = Date()
        val idAccion = Fb.acciones.push().key ?: return
        val usuarioMostrar = Seguridad.formatearRut(rutActual)

        // Se guarda todo junto: estado, acción y contador
        val cambios = mapOf<String, Any>(
            "circuito/estado" to activar,
            "circuito/actualizadoPor" to usuarioMostrar,
            "acciones/$idAccion" to mapOf(
                "fecha" to SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(ahora),
                "hora" to SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(ahora),
                "usuario" to usuarioMostrar,
                "accion" to if (activar) "Activación" else "Desactivación",
                "distancia" to -1,
                "timestamp" to ServerValue.TIMESTAMP
            ),
            (if (activar) "estadisticas/activaciones" else "estadisticas/desactivaciones")
                    to ServerValue.increment(1)
        )

        // Sin conexión el cambio queda guardado en el teléfono y se envía al reconectar
        if (!conectado) {
            Fb.db.updateChildren(cambios)
            toast("Sin conexión: la acción se enviará al reconectar")
            return
        }

        b.btnActivar.isEnabled = false
        b.btnDesactivar.isEnabled = false
        Fb.db.updateChildren(cambios)
            .addOnSuccessListener { toast(if (activar) "Circuito activado" else "Circuito desactivado") }
            .addOnFailureListener { toast("No se pudo enviar: ${it.message}") }
            .addOnCompleteListener {
                b.btnActivar.isEnabled = true
                b.btnDesactivar.isEnabled = true
            }
    }

    override fun onDestroy() {
        listener?.let { Fb.circuito.removeEventListener(it) }
        listenerConexion?.let { refConexion.removeEventListener(it) }
        super.onDestroy()
    }
}

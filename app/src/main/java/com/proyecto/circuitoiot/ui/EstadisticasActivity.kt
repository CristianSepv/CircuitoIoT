package com.proyecto.circuitoiot.ui

import android.os.Bundle
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.proyecto.circuitoiot.data.Estadisticas
import com.proyecto.circuitoiot.data.Fb
import com.proyecto.circuitoiot.databinding.ActivityEstadisticasBinding

class EstadisticasActivity : BaseActivity() {

    private var listener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!haySesion()) return
        val b = ActivityEstadisticasBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.tvNombre.text = nombreActual
        b.btnVolver.setOnClickListener { finish() }

        // Lee los contadores en tiempo real
        listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val e = s.getValue(Estadisticas::class.java) ?: Estadisticas()
                b.tvActivaciones.text = e.activaciones.toString()
                b.tvDesactivaciones.text = e.desactivaciones.toString()
                b.tvObstaculos.text = e.obstaculos.toString()
                b.tvDistanciaTotal.text = "${e.distanciaTotal} cm"
            }
            override fun onCancelled(e: DatabaseError) = toast("Error: ${e.message}")
        }
        Fb.asegurarAuth({ Fb.estadisticas.addValueEventListener(listener!!) }, { toast(it) })
    }

    override fun onDestroy() {
        listener?.let { Fb.estadisticas.removeEventListener(it) }
        super.onDestroy()
    }
}

package com.proyecto.circuitoiot.ui

import android.content.Intent
import android.os.Bundle
import com.google.firebase.auth.FirebaseAuth
import com.proyecto.circuitoiot.databinding.ActivityMenuBinding
import com.proyecto.circuitoiot.util.Sesion

class MenuActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!haySesion()) return
        val b = ActivityMenuBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.tvNombre.text = nombreActual

        b.btnCircuito.setOnClickListener { abrir(CircuitoActivity::class.java) }
        b.btnAcciones.setOnClickListener { abrir(AccionesActivity::class.java) }
        b.btnEstadisticas.setOnClickListener { abrir(EstadisticasActivity::class.java) }
        b.btnPerfil.setOnClickListener { abrir(PerfilActivity::class.java) }
        // Cierra la sesión y vuelve al login
        b.btnCerrar.setOnClickListener {
            Sesion.cerrar(this)
            FirebaseAuth.getInstance().signOut()
            irAlLogin()
        }
    }

    private fun abrir(clase: Class<*>) = startActivity(Intent(this, clase))
}

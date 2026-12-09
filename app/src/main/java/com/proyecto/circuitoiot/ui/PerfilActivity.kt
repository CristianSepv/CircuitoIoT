package com.proyecto.circuitoiot.ui

import android.os.Bundle
import com.proyecto.circuitoiot.data.Fb
import com.proyecto.circuitoiot.data.Usuario
import com.proyecto.circuitoiot.databinding.ActivityPerfilBinding
import com.proyecto.circuitoiot.util.Seguridad

class PerfilActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!haySesion()) return
        val b = ActivityPerfilBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.tvNombre.text = nombreActual
        b.btnVolver.setOnClickListener { finish() }

        Fb.asegurarAuth({
            Fb.usuarios.child(rutActual).get()
                .addOnSuccessListener { snap ->
                    val u = snap.getValue(Usuario::class.java) ?: return@addOnSuccessListener
                    b.tvRut.text = Seguridad.formatearRut(u.rut)
                    b.tvNombreP.text = u.nombre
                    b.tvApellido.text = u.apellido
                    b.tvCorreo.text = u.correo
                    b.tvCargo.text = u.cargo

                    // La contraseña está cifrada, por eso no se muestra
                    b.tvPass.text = "••••••••"
                }
                .addOnFailureListener { toast("Error: ${it.message}") }
        }, { toast(it) })
    }
}

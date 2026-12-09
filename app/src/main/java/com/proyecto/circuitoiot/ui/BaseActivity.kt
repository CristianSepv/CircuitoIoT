package com.proyecto.circuitoiot.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.proyecto.circuitoiot.util.Sesion

// Pantallas que requieren sesión iniciada
abstract class BaseActivity : AppCompatActivity() {

    protected lateinit var rutActual: String
    protected val nombreActual: String get() = Sesion.nombreCompleto(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rut = Sesion.rut(this)
        // Sin sesión vuelve al login
        if (rut == null) {
            irAlLogin()
            return
        }
        rutActual = rut
    }

    protected fun haySesion(): Boolean = ::rutActual.isInitialized

    protected fun irAlLogin() {
        startActivity(Intent(this, LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    protected fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}

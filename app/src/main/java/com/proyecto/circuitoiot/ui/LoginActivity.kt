package com.proyecto.circuitoiot.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.proyecto.circuitoiot.data.Fb
import com.proyecto.circuitoiot.data.Usuario
import com.proyecto.circuitoiot.databinding.ActivityLoginBinding
import com.proyecto.circuitoiot.util.Seguridad
import com.proyecto.circuitoiot.util.Sesion

class LoginActivity : AppCompatActivity() {

    private lateinit var b: ActivityLoginBinding

    // Bloqueo después de 3 intentos fallidos
    private var intentosFallidos = 0
    private var bloqueadoHasta = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Si ya hay sesión, va directo al menú
        if (Sesion.rut(this) != null) {
            irAlMenu(); return
        }

        b = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.btnLogin.setOnClickListener { iniciarSesion() }
        b.btnCrear.setOnClickListener { startActivity(Intent(this, RegistroActivity::class.java)) }
    }

    private fun iniciarSesion() {
        val ahora = SystemClock.elapsedRealtime()
        if (ahora < bloqueadoHasta) {
            toast("Demasiados intentos. Espera ${(bloqueadoHasta - ahora) / 1000 + 1} s")
            return
        }

        val rut = Seguridad.normalizarRut(b.etRut.text.toString())
        val pass = b.etPass.text.toString()

        if (!Seguridad.rutValido(rut)) { b.etRut.error = "RUT inválido"; return }
        if (pass.isEmpty()) { b.etPass.error = "Ingresa tu contraseña"; return }

        cargando(true)
        Fb.asegurarAuth(
            onOk = {
                // Busca el usuario por RUT y compara la contraseña
                Fb.usuarios.child(rut).get()
                    .addOnSuccessListener { snap ->
                        cargando(false)
                        val u = snap.getValue(Usuario::class.java)
                        if (u != null && Seguridad.verificarPassword(pass, u.salt, u.passHash)) {
                            intentosFallidos = 0
                            Sesion.iniciar(this, u.rut, u.nombre, u.apellido)
                            irAlMenu()
                        } else {
                            fallo()
                        }
                    }
                    .addOnFailureListener {
                        cargando(false)
                        toast("Error de conexión: ${it.message}")
                    }
            },
            onError = { cargando(false); toast(it) }
        )
    }

    private fun fallo() {
        intentosFallidos++

        toast("RUT o contraseña incorrectos")
        if (intentosFallidos >= 3) {
            bloqueadoHasta = SystemClock.elapsedRealtime() + 30_000
            intentosFallidos = 0
            toast("Login bloqueado por 30 segundos")
        }
    }

    private fun irAlMenu() {
        startActivity(Intent(this, MenuActivity::class.java))
        finish()
    }

    private fun cargando(si: Boolean) {
        b.progreso.visibility = if (si) View.VISIBLE else View.GONE
        b.btnLogin.isEnabled = !si
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}

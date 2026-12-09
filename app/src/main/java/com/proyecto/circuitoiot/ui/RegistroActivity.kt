package com.proyecto.circuitoiot.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.proyecto.circuitoiot.data.Fb
import com.proyecto.circuitoiot.databinding.ActivityRegistroBinding
import com.proyecto.circuitoiot.util.Seguridad

class RegistroActivity : AppCompatActivity() {

    private lateinit var b: ActivityRegistroBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRegistroBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.btnRegistrar.setOnClickListener { registrar() }
        b.btnVolver.setOnClickListener { finish() }
    }

    private fun registrar() {
        val rut = Seguridad.normalizarRut(b.etRut.text.toString())
        val nombre = b.etNombre.text.toString().trim()
        val apellido = b.etApellido.text.toString().trim()
        val correo = b.etCorreo.text.toString().trim().lowercase()
        val cargo = b.spCargo.selectedItem.toString()
        val pass = b.etPass.text.toString()
        val pass2 = b.etPass2.text.toString()

        // Validaciones de los campos
        when {
            !Seguridad.rutValido(rut) -> { b.etRut.error = "RUT inválido"; return }
            nombre.isEmpty() -> { b.etNombre.error = "Obligatorio"; return }
            apellido.isEmpty() -> { b.etApellido.error = "Obligatorio"; return }
            !Seguridad.correoValido(correo) -> { b.etCorreo.error = "Correo inválido"; return }
            b.spCargo.selectedItemPosition == 0 -> { toast("Selecciona un cargo"); return }
            pass.length < 6 -> { b.etPass.error = "Mínimo 6 caracteres"; return }
            !pass.any { it.isDigit() } || !pass.any { it.isLetter() } -> {
                b.etPass.error = "Debe tener letras y números"; return
            }
            pass != pass2 -> { b.etPass2.error = "Las contraseñas no coinciden"; return }
        }

        b.btnRegistrar.isEnabled = false
        Fb.asegurarAuth(
            onOk = {
                val ref = Fb.usuarios.child(rut)
                ref.get().addOnSuccessListener { snap ->
                    // No permite RUT repetido
                    if (snap.exists()) {
                        b.btnRegistrar.isEnabled = true
                        b.etRut.error = "Este RUT ya está registrado"
                        return@addOnSuccessListener
                    }
                    // Se guarda la contraseña cifrada, no la original
                    val salt = Seguridad.generarSalt()
                    val usuario = mapOf(
                        "rut" to rut,
                        "nombre" to nombre,
                        "apellido" to apellido,
                        "correo" to correo,
                        "cargo" to cargo,
                        "passHash" to Seguridad.hashPassword(pass, salt),
                        "salt" to salt
                    )
                    ref.setValue(usuario)
                        .addOnSuccessListener {
                            toast("Cuenta creada. Ya puedes iniciar sesión")
                            finish()
                        }
                        .addOnFailureListener {
                            b.btnRegistrar.isEnabled = true
                            toast("No se pudo registrar: ${it.message}")
                        }
                }.addOnFailureListener {
                    b.btnRegistrar.isEnabled = true
                    toast("Error de conexión: ${it.message}")
                }
            },
            onError = { b.btnRegistrar.isEnabled = true; toast(it) }
        )
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}

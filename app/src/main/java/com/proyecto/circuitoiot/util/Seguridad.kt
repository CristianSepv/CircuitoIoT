package com.proyecto.circuitoiot.util

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Funciones de seguridad: contraseñas y validaciones
object Seguridad {

    private const val ITERACIONES = 10_000
    private const val LARGO_CLAVE_BITS = 256

    // Genera un salt aleatorio para cada usuario
    fun generarSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    // Cifra la contraseña con PBKDF2
    fun hashPassword(password: String, salt: String): String {
        val spec = PBEKeySpec(
            password.toCharArray(),
            Base64.decode(salt, Base64.NO_WRAP),
            ITERACIONES,
            LARGO_CLAVE_BITS
        )
        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    // Compara la contraseña ingresada con la guardada
    fun verificarPassword(password: String, salt: String, hashGuardado: String): Boolean {
        val calculado = hashPassword(password, salt)
        return MessageDigest.isEqual(calculado.toByteArray(), hashGuardado.toByteArray())
    }

    // Deja el RUT como 11111111-1
    fun normalizarRut(rut: String): String {
        val limpio = rut.replace(".", "").replace(" ", "").replace("-", "").uppercase()
        if (limpio.length < 2) return limpio
        return limpio.dropLast(1) + "-" + limpio.last()
    }

    // Revisa el dígito verificador
    fun rutValido(rut: String): Boolean {
        val r = normalizarRut(rut)
        if (!Regex("^\\d{7,8}-[\\dK]$").matches(r)) return false
        val cuerpo = r.substringBefore("-")
        val dv = r.last()
        var suma = 0
        var multiplicador = 2
        for (c in cuerpo.reversed()) {
            suma += (c - '0') * multiplicador
            multiplicador = if (multiplicador == 7) 2 else multiplicador + 1
        }
        val esperado = when (val resto = 11 - (suma % 11)) {
            11 -> '0'
            10 -> 'K'
            else -> ('0' + resto)
        }
        return dv == esperado
    }

    // Muestra el RUT con puntos
    fun formatearRut(rut: String): String {
        val r = normalizarRut(rut)
        val cuerpo = r.substringBefore("-")
        val dv = r.substringAfter("-", "")
        val conPuntos = cuerpo.reversed().chunked(3).joinToString(".").reversed()
        return if (dv.isEmpty()) conPuntos else "$conPuntos-$dv"
    }

    fun correoValido(correo: String): Boolean =
        android.util.Patterns.EMAIL_ADDRESS.matcher(correo).matches()
}

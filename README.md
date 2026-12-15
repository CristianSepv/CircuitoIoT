# Circuito IoT

App Android en Kotlin que controla un circuito con un ESP32 y un sensor ultrasónico. La app y el ESP32 se comunican por Wi-Fi usando Firebase Realtime Database.

## Qué hace la app

- Login y registro con RUT y contraseña (usuarios guardados en Firebase)
- Menú con el nombre del usuario
- Activar y desactivar el circuito
- Ver las acciones realizadas (fecha, hora, usuario, acción y distancia)
- Ver estadísticas: activaciones, desactivaciones, obstáculos y distancia total
- Ver el perfil del usuario

Si se usa en dos celulares al mismo tiempo, los cambios se ven en los dos al instante. Sin internet, la app guarda las acciones y las envía al reconectar.

## ESP32

Está en la carpeta `arduino`. Lee el estado del circuito desde Firebase y, cuando está activado, mide la distancia con el HC-SR04:

- 40 cm o menos: registra "Obstáculo Detectado"
- 10 cm o menos: registra "Cerca de Impactar" y suena el buzzer

Si pierde el Wi-Fi, reintenta cada 5 segundos y guarda hasta 20 eventos para subirlos después. Por el Monitor Serie (115200) acepta los comandos ACTIVAR, DESACTIVAR y ESTADO.

Usa la librería ArduinoJson. Hay que copiar `secrets.example.h` como `secrets.h` y poner los datos del Wi-Fi y de Firebase.

## Por qué Firebase y Wi-Fi

- Firebase sincroniza en tiempo real y el ESP32 puede conectarse directo, sin montar un servidor.
- Wi-Fi permite controlar el circuito desde cualquier lugar y desde varios celulares a la vez. Bluetooth solo conecta uno a uno y a poca distancia.

## Seguridad

- Las contraseñas se guardan cifradas (PBKDF2 con salt), nunca en texto plano.
- El login se bloquea 30 segundos después de 3 intentos fallidos.
- Se valida el RUT, el correo y la contraseña al registrarse.
- Las reglas de Firebase solo dejan leer y escribir a la app, y el historial de acciones no se puede borrar ni modificar.
- Toda la comunicación va por HTTPS.
- Las claves (`google-services.json` y `secrets.h`) no están en el repositorio.

## Estructura de la base de datos

```
usuarios/{rut}     datos del usuario
circuito           estado, quién lo cambió y distancia actual
acciones/{id}      historial de acciones
estadisticas       contadores
```

## Cómo ejecutarlo

Las claves no están en el repositorio, así que hay que usar un proyecto de Firebase propio:

1. Crear un proyecto en Firebase y una Realtime Database.
2. En Reglas, pegar el contenido de `firebase/database.rules.json` y publicar.
3. En Authentication, activar el acceso Anónimo.
4. Agregar una app Android con el paquete `com.proyecto.circuitoiot`, descargar `google-services.json` y ponerlo en la carpeta `app/`.
5. Abrir el proyecto en Android Studio y ejecutar.

Para el ESP32: copiar `secrets.example.h` como `secrets.h` y completar el Wi-Fi, la URL de la base de datos y el secreto (Configuración del proyecto → Cuentas de servicio → Secretos de la base de datos).

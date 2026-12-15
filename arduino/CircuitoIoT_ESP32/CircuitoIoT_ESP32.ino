#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <HTTPClient.h>
#include <ArduinoJson.h>
#include <time.h>
#include "secrets.h"

// Pines
const int PIN_TRIG   = 5;
const int PIN_ECHO   = 18;
const int PIN_LED    = 2;
const int PIN_BUZZER = 15;

// Distancias en cm
const int UMBRAL_OBSTACULO = 40;
const int UMBRAL_IMPACTO   = 10;

// Tiempos en ms
const unsigned long INTERVALO_ESTADO    = 1000;
const unsigned long INTERVALO_MEDICION  = 300;
const unsigned long INTERVALO_RECONEXION = 5000;

bool   circuitoActivo = false;
String usuarioActual  = "ESP32";
int    zonaAnterior   = 0;
long   ultimaDistPublicada = -100;
unsigned long tEstado = 0, tMedicion = 0, tReconexion = 0;

WiFiClientSecure clienteTLS;

// Cola de eventos guardados mientras no hay conexión
struct Evento {
  char fecha[11];
  char hora[9];
  char usuario[20];
  char accion[24];
  long distancia;
};
const int MAX_COLA = 20;
Evento cola[MAX_COLA];
int enCola = 0;

bool hayConexion() {
  return WiFi.status() == WL_CONNECTED;
}

// Envía una petición a Firebase por HTTPS y dice si salió bien
bool fbRequest(const char* metodo, const String& ruta, const String& cuerpo, String* respuesta = nullptr) {
  if (!hayConexion()) return false;
  HTTPClient http;
  String url = String(FB_HOST) + ruta + ".json?auth=" + FB_SECRET;
  http.begin(clienteTLS, url);
  http.addHeader("Content-Type", "application/json");
  int codigo = http.sendRequest(metodo, cuerpo);
  if (respuesta && codigo == 200) *respuesta = http.getString();
  http.end();
  if (codigo != 200) Serial.printf("[Firebase] %s %s -> error %d\n", metodo, ruta.c_str(), codigo);
  return codigo == 200;
}

// Fecha y hora actual
void fechaHora(char* fecha, char* hora) {
  struct tm t;
  if (getLocalTime(&t, 100)) {
    strftime(fecha, 11, "%d-%m-%Y", &t);
    strftime(hora, 9, "%H:%M:%S", &t);
  } else {
    strcpy(fecha, "--");
    strcpy(hora, "--");
  }
}

// Mide la distancia con el HC-SR04
long medirUnaVez() {
  digitalWrite(PIN_TRIG, LOW);
  delayMicroseconds(2);
  digitalWrite(PIN_TRIG, HIGH);
  delayMicroseconds(10);
  digitalWrite(PIN_TRIG, LOW);
  unsigned long duracion = pulseIn(PIN_ECHO, HIGH, 30000);
  if (duracion == 0) return -1;
  return duracion * 0.0343 / 2;
}

// Toma 3 medidas y usa la del medio
long medirDistancia() {
  long a = medirUnaVez(); delay(15);
  long b = medirUnaVez(); delay(15);
  long c = medirUnaVez();
  if (a > b) { long x = a; a = b; b = x; }
  if (b > c) { long x = b; b = c; c = x; }
  if (a > b) { long x = a; a = b; b = x; }
  return b;
}

// Sube un evento a /acciones y suma en /estadisticas
bool subirEvento(const Evento& e, bool esObstaculo) {
  JsonDocument doc;
  doc["fecha"] = e.fecha;
  doc["hora"] = e.hora;
  doc["usuario"] = e.usuario;
  doc["accion"] = e.accion;
  doc["distancia"] = e.distancia;
  doc["timestamp"][".sv"] = "timestamp";
  String cuerpo;
  serializeJson(doc, cuerpo);
  if (!fbRequest("POST", "/acciones", cuerpo)) return false;

  String stats;
  if (esObstaculo) {
    stats = "{\"obstaculos\":{\".sv\":{\"increment\":1}},"
            "\"distanciaTotal\":{\".sv\":{\"increment\":" + String(e.distancia) + "}}}";
  } else {
    stats = String("{\"") + (strcmp(e.accion, "Activación") == 0 ? "activaciones" : "desactivaciones") +
            "\":{\".sv\":{\"increment\":1}}}";
  }
  fbRequest("PATCH", "/estadisticas", stats);
  return true;
}

// Registra un evento: lo sube o lo guarda en la cola si no hay conexión
void registrarEvento(const char* accion, long distancia) {
  Evento e;
  fechaHora(e.fecha, e.hora);
  strncpy(e.usuario, usuarioActual.c_str(), sizeof(e.usuario) - 1);
  e.usuario[sizeof(e.usuario) - 1] = '\0';
  strncpy(e.accion, accion, sizeof(e.accion) - 1);
  e.accion[sizeof(e.accion) - 1] = '\0';
  e.distancia = distancia;

  Serial.printf("[Evento] %s %s %s a %ld cm\n", e.fecha, e.hora, e.accion, distancia);

  bool esObstaculo = distancia >= 0;
  if (!subirEvento(e, esObstaculo)) {
    if (enCola < MAX_COLA) {
      cola[enCola++] = e;
      Serial.printf("[Cola] Sin conexión, evento guardado (%d/%d)\n", enCola, MAX_COLA);
    } else {
      Serial.println("[Cola] Cola llena, se descarta el evento");
    }
  }
}

// Sube los eventos guardados cuando vuelve la conexión
void vaciarCola() {
  while (enCola > 0 && hayConexion()) {
    if (!subirEvento(cola[0], cola[0].distancia >= 0)) return;
    for (int i = 1; i < enCola; i++) cola[i - 1] = cola[i];
    enCola--;
    Serial.printf("[Cola] Evento enviado, quedan %d\n", enCola);
  }
}

void aplicarEstado(bool nuevo) {
  if (nuevo == circuitoActivo) return;
  circuitoActivo = nuevo;
  zonaAnterior = 0;
  Serial.println(circuitoActivo ? ">> Circuito ACTIVADO" : ">> Circuito DESACTIVADO");
  if (!circuitoActivo) {
    digitalWrite(PIN_LED, LOW);
    digitalWrite(PIN_BUZZER, LOW);
    fbRequest("PUT", "/circuito/distancia", "-1");
    ultimaDistPublicada = -1;
  }
}

// Lee si el circuito está activado desde la app
void leerEstadoCircuito() {
  String r;
  if (!fbRequest("GET", "/circuito", "", &r) || r == "null") return;
  JsonDocument doc;
  if (deserializeJson(doc, r)) return;
  if (doc["actualizadoPor"].is<const char*>()) usuarioActual = doc["actualizadoPor"].as<String>();
  aplicarEstado(doc["estado"] | false);
}

// Cambia el estado desde el puerto serial y lo informa a Firebase
void cambiarEstadoDesdeSerial(bool activar) {
  usuarioActual = "Serial";
  aplicarEstado(activar);
  String cuerpo = String("{\"estado\":") + (activar ? "true" : "false") + ",\"actualizadoPor\":\"Serial\"}";
  if (!fbRequest("PATCH", "/circuito", cuerpo)) Serial.println("[Serial] Sin conexión, el cambio es solo local");
  registrarEvento(activar ? "Activación" : "Desactivación", -1);
}

// Comandos por el Monitor Serie: ACTIVAR, DESACTIVAR, ESTADO
void leerSerial() {
  if (!Serial.available()) return;
  String cmd = Serial.readStringUntil('\n');
  cmd.trim();
  cmd.toUpperCase();
  if (cmd == "ACTIVAR") {
    cambiarEstadoDesdeSerial(true);
  } else if (cmd == "DESACTIVAR") {
    cambiarEstadoDesdeSerial(false);
  } else if (cmd == "ESTADO") {
    Serial.printf("Circuito: %s | WiFi: %s | Eventos en cola: %d | Distancia: %ld cm\n",
                  circuitoActivo ? "ACTIVADO" : "DESACTIVADO",
                  hayConexion() ? "conectado" : "desconectado",
                  enCola, ultimaDistPublicada);
  } else if (cmd.length() > 0) {
    Serial.println("Comandos: ACTIVAR, DESACTIVAR, ESTADO");
  }
}

// Mide, controla LED y buzzer, y registra eventos
void procesarSensor() {
  long d = medirDistancia();

  int zona = 0;
  if (d > 0 && d <= UMBRAL_IMPACTO) zona = 2;
  else if (d > 0 && d <= UMBRAL_OBSTACULO) zona = 1;

  digitalWrite(PIN_BUZZER, zona == 2 ? HIGH : LOW);
  if (zona == 1) digitalWrite(PIN_LED, (millis() / 250) % 2);
  else digitalWrite(PIN_LED, HIGH);

  // Registra solo cuando el obstáculo se acerca
  if (zona > zonaAnterior) {
    registrarEvento(zona == 2 ? "Cerca de Impactar" : "Obstáculo Detectado", d);
  }
  zonaAnterior = zona;

  if (abs(d - ultimaDistPublicada) > 2 && fbRequest("PUT", "/circuito/distancia", String(d))) {
    ultimaDistPublicada = d;
  }
}

// Reintenta la conexión Wi-Fi sin detener el sensor
void revisarWiFi() {
  static bool estabaConectado = false;
  bool conectado = hayConexion();
  if (conectado && !estabaConectado) {
    Serial.print("[WiFi] Conectado. IP: ");
    Serial.println(WiFi.localIP());
  }
  if (!conectado && estabaConectado) Serial.println("[WiFi] Conexión perdida, reintentando...");
  estabaConectado = conectado;

  if (!conectado && millis() - tReconexion >= INTERVALO_RECONEXION) {
    tReconexion = millis();
    WiFi.disconnect();
    WiFi.begin(WIFI_SSID, WIFI_PASS);
  }
}

void setup() {
  Serial.begin(115200);
  Serial.setTimeout(50);
  pinMode(PIN_TRIG, OUTPUT);
  pinMode(PIN_ECHO, INPUT);
  pinMode(PIN_LED, OUTPUT);
  pinMode(PIN_BUZZER, OUTPUT);

  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  WiFi.begin(WIFI_SSID, WIFI_PASS);

  // Hora de Chile
  configTzTime("<-04>4<-03>,M9.1.6/24,M4.1.6/24", "pool.ntp.org", "time.google.com");

  // Conexión cifrada
  clienteTLS.setInsecure();

  Serial.println("Listo. Comandos: ACTIVAR, DESACTIVAR, ESTADO");
}

void loop() {
  unsigned long ahora = millis();

  revisarWiFi();
  leerSerial();

  if (hayConexion() && ahora - tEstado >= INTERVALO_ESTADO) {
    tEstado = ahora;
    leerEstadoCircuito();
    vaciarCola();
  }

  if (circuitoActivo && ahora - tMedicion >= INTERVALO_MEDICION) {
    tMedicion = ahora;
    procesarSensor();
  }
}

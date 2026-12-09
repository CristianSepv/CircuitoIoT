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
const unsigned long INTERVALO_ESTADO  = 1000;
const unsigned long INTERVALO_MEDICION = 300;

bool   circuitoActivo   = false;
String usuarioActual    = "ESP32";
int    zonaAnterior     = 0;
long   ultimaDistPublicada = -100;
unsigned long tEstado = 0, tMedicion = 0;

WiFiClientSecure clienteTLS;

// Envía una petición a Firebase por HTTPS
String fbRequest(const char* metodo, const String& ruta, const String& cuerpo = "") {
  if (WiFi.status() != WL_CONNECTED) return "";
  HTTPClient http;
  String url = String(FB_HOST) + ruta + ".json?auth=" + FB_SECRET;
  http.begin(clienteTLS, url);
  http.addHeader("Content-Type", "application/json");
  int codigo = http.sendRequest(metodo, cuerpo);
  String respuesta = (codigo > 0) ? http.getString() : "";
  if (codigo != 200) {
    Serial.printf("[Firebase] %s %s -> %d\n", metodo, ruta.c_str(), codigo);
  }
  http.end();
  return respuesta;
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

// Guarda el evento en /acciones y suma en /estadisticas
void registrarEvento(const char* accion, long distancia) {
  char fecha[11], hora[9];
  fechaHora(fecha, hora);

  JsonDocument doc;
  doc["fecha"] = fecha;
  doc["hora"] = hora;
  doc["usuario"] = usuarioActual;
  doc["accion"] = accion;
  doc["distancia"] = distancia;
  doc["timestamp"][".sv"] = "timestamp";
  String cuerpo;
  serializeJson(doc, cuerpo);
  fbRequest("POST", "/acciones", cuerpo);

  String stats = "{\"obstaculos\":{\".sv\":{\"increment\":1}},"
                 "\"distanciaTotal\":{\".sv\":{\"increment\":" + String(distancia) + "}}}";
  fbRequest("PATCH", "/estadisticas", stats);

  Serial.printf("[Evento] %s a %ld cm (%s)\n", accion, distancia, usuarioActual.c_str());
}

// Lee si el circuito está activado desde la app
void leerEstadoCircuito() {
  String r = fbRequest("GET", "/circuito");
  if (r.length() == 0 || r == "null") return;

  JsonDocument doc;
  if (deserializeJson(doc, r)) return;

  bool nuevo = doc["estado"] | false;
  if (doc["actualizadoPor"].is<const char*>()) usuarioActual = doc["actualizadoPor"].as<String>();

  if (nuevo != circuitoActivo) {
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

  if (abs(d - ultimaDistPublicada) > 2) {
    fbRequest("PUT", "/circuito/distancia", String(d));
    ultimaDistPublicada = d;
  }
}

// Conexión a Wi-Fi
void conectarWiFi() {
  Serial.print("Conectando a WiFi");
  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASS);
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.print("\nConectado. IP: ");
  Serial.println(WiFi.localIP());
}

void setup() {
  Serial.begin(115200);
  pinMode(PIN_TRIG, OUTPUT);
  pinMode(PIN_ECHO, INPUT);
  pinMode(PIN_LED, OUTPUT);
  pinMode(PIN_BUZZER, OUTPUT);

  conectarWiFi();

  // Hora de Chile
  configTzTime("<-04>4<-03>,M9.1.6/24,M4.1.6/24", "pool.ntp.org", "time.google.com");

  // Conexión cifrada
  clienteTLS.setInsecure();

  Serial.println("Listo. Esperando órdenes desde la app...");
}

void loop() {
  if (WiFi.status() != WL_CONNECTED) {
    digitalWrite(PIN_BUZZER, LOW);
    conectarWiFi();
  }

  unsigned long ahora = millis();

  if (ahora - tEstado >= INTERVALO_ESTADO) {
    tEstado = ahora;
    leerEstadoCircuito();
  }

  if (circuitoActivo && ahora - tMedicion >= INTERVALO_MEDICION) {
    tMedicion = ahora;
    procesarSensor();
  }
}

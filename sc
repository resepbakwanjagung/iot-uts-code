#include <ESP8266WiFi.h>
#include <ESP8266HTTPClient.h>
#include <WiFiClientSecure.h>

// ---------------------------------------------------------------
// WiFi Credentials
// ---------------------------------------------------------------
char ssid[] = "UNTIRTA";
char pass[] = "untirtajawara";

// ---------------------------------------------------------------
// Pin Definitions
// ---------------------------------------------------------------
#define FLAME_SENSOR D1   // Output sensor flame (LOW = api terdeteksi)
#define LED_RED      D2   // LED merah (bahaya)
#define LED_GREEN    D3   // LED hijau (aman)
#define BUZZER       D5   // Buzzer alarm

// ---------------------------------------------------------------
// Variables
// ---------------------------------------------------------------
bool flameDetected = false;
bool lastFlameState = false;
unsigned long lastNotification = 0;
const unsigned long NOTIFICATION_INTERVAL = 60000; // Notifikasi setiap 60 detik

// ---------------------------------------------------------------
// Fungsi indikator koneksi WiFi
// ---------------------------------------------------------------
void wifiConnectIndicator() {
  for (int i = 0; i < 3; i++) {
    digitalWrite(LED_RED, HIGH);
    digitalWrite(LED_GREEN, HIGH);
    digitalWrite(BUZZER, HIGH);
    delay(200);
    digitalWrite(LED_RED, LOW);
    digitalWrite(LED_GREEN, LOW);
    digitalWrite(BUZZER, LOW);
    delay(200);
  }
}

void wifiConnectedIndicator() {
  for (int i = 0; i < 2; i++) {
    digitalWrite(LED_GREEN, HIGH);
    digitalWrite(BUZZER, HIGH);
    delay(100);
    digitalWrite(LED_GREEN, LOW);
    digitalWrite(BUZZER, LOW);
    delay(100);
  }
  digitalWrite(LED_GREEN, HIGH);
}

// ---------------------------------------------------------------
// Fungsi kirim data ke API (HTTPS Request)
// ---------------------------------------------------------------
void sendAPIRequest(const String& url) {
  if (WiFi.status() == WL_CONNECTED) {
    WiFiClientSecure client;  // gunakan koneksi HTTPS
    HTTPClient http;

    client.setInsecure(); // abaikan verifikasi sertifikat SSL

    Serial.print("Mengirim HTTPS GET ke: ");
    Serial.println(url);

    if (http.begin(client, url)) {
      int httpCode = http.GET();

      if (httpCode > 0) {
        Serial.printf("Response [%d]: %s\n", httpCode, http.getString().c_str());
      } else {
        Serial.printf("Gagal kirim HTTPS GET! Error: %s\n", http.errorToString(httpCode).c_str());
      }

      http.end();
    } else {
      Serial.println("Gagal inisialisasi koneksi HTTPS!");
    }
  } else {
    Serial.println("Tidak dapat mengirim API - WiFi tidak terhubung!");
  }
}

// ---------------------------------------------------------------
// Setup
// ---------------------------------------------------------------
void setup() {
  Serial.begin(115200);
  delay(100);

  pinMode(FLAME_SENSOR, INPUT);
  pinMode(LED_RED, OUTPUT);
  pinMode(LED_GREEN, OUTPUT);
  pinMode(BUZZER, OUTPUT);

  digitalWrite(LED_RED, LOW);
  digitalWrite(LED_GREEN, LOW);
  digitalWrite(BUZZER, LOW);

  Serial.println("\n=== ESP8266 Flame Detector + API ===");
  Serial.println("Menghubungkan ke WiFi...");

  wifiConnectIndicator();
  WiFi.begin(ssid, pass);

  int wifiAttempts = 0;
  while (WiFi.status() != WL_CONNECTED && wifiAttempts < 40) {
    digitalWrite(LED_RED, !digitalRead(LED_RED));
    delay(250);
    Serial.print(".");
    wifiAttempts++;
  }

  digitalWrite(LED_RED, LOW);

  if (WiFi.status() == WL_CONNECTED) {
    Serial.println("\nWiFi terhubung!");
    Serial.print("IP Address: ");
    Serial.println(WiFi.localIP());
    wifiConnectedIndicator();
    Serial.println("Sistem siap...\n");
  } else {
    Serial.println("\nGagal terhubung ke WiFi!");
    while (1) {
      digitalWrite(LED_RED, HIGH);
      digitalWrite(BUZZER, HIGH);
      delay(500);
      digitalWrite(LED_RED, LOW);
      digitalWrite(BUZZER, LOW);
      delay(500);
    }
  }
}

// ---------------------------------------------------------------
// Fungsi utama pengecekan api
// ---------------------------------------------------------------
void checkFlame() {
  if (WiFi.status() != WL_CONNECTED) {
    Serial.println("WiFi terputus! Reconnecting...");
    digitalWrite(LED_RED, HIGH);
    digitalWrite(LED_GREEN, LOW);
    return;
  }

  int sensorValue = digitalRead(FLAME_SENSOR);
  flameDetected = (sensorValue == LOW); // LOW artinya api terdeteksi

  if (flameDetected) {
    digitalWrite(LED_RED, HIGH);
    digitalWrite(LED_GREEN, LOW);
    digitalWrite(BUZZER, HIGH);

    unsigned long currentTime = millis();
    if (currentTime - lastNotification > NOTIFICATION_INTERVAL || !lastFlameState) {
      lastNotification = currentTime;
      sendAPIRequest("https://devlabfortirta.cloud/iot-flame/nyala");
    }

    Serial.println("🔥 Api terdeteksi!");
  } else {
    digitalWrite(LED_RED, LOW);
    digitalWrite(LED_GREEN, HIGH);
    digitalWrite(BUZZER, LOW);

    if (lastFlameState) {
      sendAPIRequest("https://devlabfortirta.cloud/iot-flame/mati");
    }

    Serial.println("✅ Aman - Tidak ada api");
  }

  lastFlameState = flameDetected;
}

// ---------------------------------------------------------------
// Loop utama
// ---------------------------------------------------------------
void loop() {
  checkFlame();
  delay(500); // pengecekan setiap 0,5 detik
}

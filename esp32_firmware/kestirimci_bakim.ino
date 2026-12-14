/*
  ==============================================================================
  Bitirme Projesi: Kenar Bilişim Tabanlı Dinamik Ortam Profili Öğrenen ve
                   İstatistiksel Anomali Tespiti Yapan Akıllı Kestirimci Bakım Sistemi
  Geliştirici: Habib
  Donanım: ESP32 DevKit V1 + MPU-6050 (D21/D22) + MAX4466 (D34) + DS18B20 (D4)
  ==============================================================================
*/

#include <WiFi.h>
#include <PubSubClient.h>
#include <Wire.h>
#include <Adafruit_MPU6050.h>
#include <Adafruit_Sensor.h>
#include <OneWire.h>
#include <DallasTemperature.h>
#include <ArduinoJson.h>
#include <math.h>

// PİN TANIMLAMALARI
#define PIN_ONEWIRE     4   // DS18B20 Dijital Sıcaklık (D4)
#define PIN_MIC_ANALOG  34  // MAX4466 Analog Ses (D34)
#define PIN_LED_BLUE    2   // Mavi LED / ESP32 Dahili LED (D2)
#define PIN_LED_GREEN   5   // Yeşil LED (D5)
#define PIN_LED_RED     19  // Kırmızı LED (D19)
#define PIN_BUZZER      18  // Aktif Buzzer (D18)
#define PIN_RELAY       23  // Röle Sinyali (D23)

// AĞ VE MQTT AYARLARI (Yüklemeden önce kendi Wi-Fi / Hotspot bilgilerinizi girin)
const char* WIFI_SSID     = "YOUR_WIFI_SSID";
const char* WIFI_PASS     = "YOUR_WIFI_PASSWORD";

const char* MQTT_BROKER   = "broker.hivemq.com";
const int   MQTT_PORT     = 1883;

const char* TOPIC_TELEMETRY = "bitirme/proje/telemetri";
const char* TOPIC_ALARM     = "bitirme/proje/alarm";
const char* TOPIC_COMMAND   = "bitirme/proje/komut";

WiFiClient espClient;
PubSubClient mqttClient(espClient);

Adafruit_MPU6050 mpu;
OneWire oneWire(PIN_ONEWIRE);
DallasTemperature tempSensor(&oneWire);

enum SystemState {
  STATE_CALIBRATING,
  STATE_MONITORING,
  STATE_ANOMALY
};

SystemState currentState = STATE_CALIBRATING;

struct SensorReading {
  float temperature;
  float vibration;
  float sound;
};

struct BaselineModel {
  float mean_temp, std_temp, upper_temp, lower_temp;
  float mean_vib, std_vib, upper_vib;
  float mean_sound, std_sound, upper_sound;
};

BaselineModel baseline;

const int CALIB_SAMPLES = 30;
float temp_buffer[CALIB_SAMPLES];
float vib_buffer[CALIB_SAMPLES];
float sound_buffer[CALIB_SAMPLES];
int calib_index = 0;

int consecutive_anomalies = 0;
const int ANOMALY_CONFIRM_THRESHOLD = 3;

unsigned long lastSampleTime = 0;
const unsigned long SAMPLE_INTERVAL = 150;

unsigned long lastMqttPubTime = 0;
const unsigned long MQTT_PUB_INTERVAL = 350;

float currentTemp = 25.0f;
unsigned long lastTempRequest = 0;

// Doğrulanan DS18B20 Sıcaklık Okuma Fonksiyonu
void updateTemperature() {
  tempSensor.begin();
  int cihazSayisi = tempSensor.getDeviceCount();
  tempSensor.requestTemperatures();
  float sicaklik = tempSensor.getTempCByIndex(0);

  if (cihazSayisi > 0 && sicaklik != DEVICE_DISCONNECTED_C && sicaklik > -50.0f && sicaklik < 125.0f) {
    currentTemp = sicaklik;
  }
}

SensorReading readSensors() {
  SensorReading sr;

  // 1. Sıcaklık (Saniyede 1 kez güncellenir)
  if (millis() - lastTempRequest >= 1000) {
    lastTempRequest = millis();
    updateTemperature();
  }
  sr.temperature = currentTemp;

  // 2. Titreşim (MPU-6050 3 Eksen İvme)
  sensors_event_t a, g, temp;
  if (mpu.getEvent(&a, &g, &temp)) {
    sr.vibration = sqrt(a.acceleration.x * a.acceleration.x +
                        a.acceleration.y * a.acceleration.y +
                        a.acceleration.z * a.acceleration.z);
  } else {
    sr.vibration = 9.81f;
  }

  // 3. Ses (MAX4466 Peak-to-Peak Genlik)
  unsigned long startMillis = millis();
  int signalMax = 0;
  int signalMin = 4095;

  while (millis() - startMillis < 40) {
    int sample = analogRead(PIN_MIC_ANALOG);
    if (sample < 4096) {
      if (sample > signalMax) signalMax = sample;
      if (sample < signalMin) signalMin = sample;
    }
  }

  int peakToPeak = signalMax - signalMin;
  float db = 38.0f + ((float)peakToPeak / 4095.0f) * 57.0f;
  sr.sound = constrain(db, 38.0f, 95.0f);

  return sr;
}

void computeBaselineStatistics() {
  float sum_t = 0, sum_v = 0, sum_s = 0;
  for (int i = 0; i < CALIB_SAMPLES; i++) {
    sum_t += temp_buffer[i];
    sum_v += vib_buffer[i];
    sum_s += sound_buffer[i];
  }

  baseline.mean_temp  = sum_t / CALIB_SAMPLES;
  baseline.mean_vib   = sum_v / CALIB_SAMPLES;
  baseline.mean_sound = sum_s / CALIB_SAMPLES;

  float var_t = 0, var_v = 0, var_s = 0;
  for (int i = 0; i < CALIB_SAMPLES; i++) {
    var_t += pow(temp_buffer[i] - baseline.mean_temp, 2);
    var_v += pow(vib_buffer[i] - baseline.mean_vib, 2);
    var_s += pow(sound_buffer[i] - baseline.mean_sound, 2);
  }

  baseline.std_temp  = max(sqrt(var_t / CALIB_SAMPLES), 0.25f);
  baseline.std_vib   = max(sqrt(var_v / CALIB_SAMPLES), 0.15f);
  baseline.std_sound = max(sqrt(var_s / CALIB_SAMPLES), 1.50f);

  baseline.upper_temp  = baseline.mean_temp  + (3.0f * baseline.std_temp);
  baseline.lower_temp  = baseline.mean_temp  - (3.0f * baseline.std_temp);
  baseline.upper_vib   = baseline.mean_vib   + (3.0f * baseline.std_vib);
  baseline.upper_sound = baseline.mean_sound + (3.0f * baseline.std_sound);

  Serial.println("\n>>> [KALİBRASYON TAMAMLANDI] <<<");
  Serial.printf("Sıcaklık: Ort=%.2f °C -> Eşik=%.2f °C\n", baseline.mean_temp, baseline.upper_temp);
  Serial.printf("Titreşim: Ort=%.2f m/s² -> Eşik=%.2f m/s²\n", baseline.mean_vib, baseline.upper_vib);
  Serial.printf("Ses:      Ort=%.1f dB -> Eşik=%.1f dB\n", baseline.mean_sound, baseline.upper_sound);
}

void setLeds(bool blue, bool green, bool red) {
  digitalWrite(PIN_LED_BLUE,  blue  ? HIGH : LOW);
  digitalWrite(PIN_LED_GREEN, green ? HIGH : LOW);
  digitalWrite(PIN_LED_RED,   red   ? HIGH : LOW);
}

void triggerAlarmActuators(bool alarmActive) {
  digitalWrite(PIN_BUZZER, alarmActive ? HIGH : LOW);
  digitalWrite(PIN_RELAY,  alarmActive ? HIGH : LOW);
}

void connectWiFi() {
  Serial.print("Wi-Fi Agina Baglaniliyor: ");
  Serial.println(WIFI_SSID);
  WiFi.begin(WIFI_SSID, WIFI_PASS);

  int attempts = 0;
  while (WiFi.status() != WL_CONNECTED && attempts < 25) {
    delay(400);
    Serial.print(".");
    attempts++;
  }
  if (WiFi.status() == WL_CONNECTED) {
    Serial.println("\n✅ WI-FI BAGLANDI! IP: " + WiFi.localIP().toString());
  } else {
    Serial.println("\n⚠️ Wi-Fi henuz kurulamadi.");
  }
}

void mqttCallback(char* topic, byte* payload, unsigned int length) {
  String message = "";
  for (unsigned int i = 0; i < length; i++) {
    message += (char)payload[i];
  }

  if (message.indexOf("RECALIBRATE") >= 0) {
    updateTemperature();
    calib_index = 0;
    consecutive_anomalies = 0;
    currentState = STATE_CALIBRATING;
    setLeds(true, false, false);
    triggerAlarmActuators(false);
  } else if (message.indexOf("RESET") >= 0) {
    consecutive_anomalies = 0;
    currentState = STATE_MONITORING;
    setLeds(false, true, false);
    triggerAlarmActuators(false);
  }
}

void connectMQTT() {
  if (WiFi.status() != WL_CONNECTED) return;
  if (!mqttClient.connected()) {
    String clientId = "ESP32_Edge_" + String(random(0xffff), HEX);
    if (mqttClient.connect(clientId.c_str())) {
      Serial.println("✅ MQTT BAGLANDI!");
      mqttClient.subscribe(TOPIC_COMMAND);
    }
  }
}

void publishTelemetry(const SensorReading& sr, float z_t, float z_v, float z_s) {
  if (!mqttClient.connected()) return;

  StaticJsonDocument<256> doc;
  doc["device"] = "ESP32_Edge_01";
  if (currentState == STATE_CALIBRATING) {
    doc["state"] = "CALIBRATING";
  } else if (currentState == STATE_ANOMALY) {
    doc["state"] = "ANOMALY";
  } else {
    doc["state"] = "MONITORING";
  }
  doc["temp"]    = serialized(String(sr.temperature, 2));
  doc["vib"]     = serialized(String(sr.vibration, 2));
  doc["sound"]   = serialized(String(sr.sound, 1));
  doc["z_temp"]  = serialized(String(z_t, 2));
  doc["z_vib"]   = serialized(String(z_v, 2));
  doc["z_sound"] = serialized(String(z_s, 2));

  char buffer[256];
  serializeJson(doc, buffer);
  mqttClient.publish(TOPIC_TELEMETRY, buffer);
  Serial.printf("[TELEMETRI] %s\n", buffer);
}

void publishAlarm(const char* reason, float curVal, float meanVal, float threshold, float zScore) {
  if (!mqttClient.connected()) return;

  StaticJsonDocument<300> doc;
  doc["device"]        = "ESP32_Edge_01";
  doc["type"]          = "CRITICAL_ANOMALY";
  doc["param"]         = reason;
  doc["current_val"]   = serialized(String(curVal, 2));
  doc["baseline_mean"] = serialized(String(meanVal, 2));
  doc["safe_threshold"]= serialized(String(threshold, 2));
  doc["z_score"]       = serialized(String(zScore, 2));
  doc["relay_cut"]     = true;

  char buffer[300];
  serializeJson(doc, buffer);
  mqttClient.publish(TOPIC_ALARM, buffer);
}

void setup() {
  Serial.begin(115200);
  delay(300);

  pinMode(PIN_LED_BLUE,  OUTPUT);
  pinMode(PIN_LED_GREEN, OUTPUT);
  pinMode(PIN_LED_RED,   OUTPUT);
  pinMode(PIN_BUZZER,    OUTPUT);
  pinMode(PIN_RELAY,     OUTPUT);
  pinMode(PIN_MIC_ANALOG, INPUT);

  setLeds(true, false, false);
  triggerAlarmActuators(false);

  // MPU6050 (SDA: D21, SCL: D22)
  Wire.begin(21, 22);
  if (mpu.begin()) {
    Serial.println("✅ MPU-6050 Titresim Sensoru Hazir.");
    mpu.setAccelerometerRange(MPU6050_RANGE_8_G);
  } else {
    Serial.println("⚠️ MPU-6050 bulunamadi!");
  }

  // DS18B20 İlk Sıcaklığı Al
  updateTemperature();
  Serial.printf("✅ DS18B20 Ilk Sicaklik: %.2f °C\n", currentTemp);

  connectWiFi();
  mqttClient.setServer(MQTT_BROKER, MQTT_PORT);
  mqttClient.setCallback(mqttCallback);
}

void loop() {
  if (WiFi.status() == WL_CONNECTED) {
    if (!mqttClient.connected()) {
      static unsigned long lastMqttRetry = 0;
      if (millis() - lastMqttRetry > 5000) {
        lastMqttRetry = millis();
        connectMQTT();
      }
    } else {
      mqttClient.loop();
    }
  }

  unsigned long currentMillis = millis();

  if (currentMillis - lastSampleTime >= SAMPLE_INTERVAL) {
    lastSampleTime = currentMillis;
    SensorReading sr = readSensors();

    if (currentState == STATE_CALIBRATING) {
      setLeds(true, false, false);
      temp_buffer[calib_index]  = sr.temperature;
      vib_buffer[calib_index]   = sr.vibration;
      sound_buffer[calib_index] = sr.sound;
      calib_index++;

      if (calib_index >= CALIB_SAMPLES) {
        computeBaselineStatistics();
        currentState = STATE_MONITORING;
        consecutive_anomalies = 0;
        setLeds(false, true, false);
      }

      if (currentMillis - lastMqttPubTime >= MQTT_PUB_INTERVAL) {
        lastMqttPubTime = currentMillis;
        publishTelemetry(sr, 0.0f, 0.0f, 0.0f);
      }
    }
    else if (currentState == STATE_MONITORING) {
      setLeds(false, true, false);

      float z_temp  = fabs(sr.temperature - baseline.mean_temp) / baseline.std_temp;
      float z_vib   = fabs(sr.vibration - baseline.mean_vib)     / baseline.std_vib;
      float z_sound = fabs(sr.sound - baseline.mean_sound)       / baseline.std_sound;

      bool temp_anomaly  = (z_temp > 3.0f && sr.temperature > baseline.upper_temp);
      bool vib_anomaly   = (z_vib > 3.0f && sr.vibration > baseline.upper_vib);
      bool sound_anomaly = (z_sound > 3.0f && sr.sound > baseline.upper_sound);

      if (temp_anomaly || vib_anomaly || sound_anomaly) {
        consecutive_anomalies++;
        if (consecutive_anomalies >= ANOMALY_CONFIRM_THRESHOLD) {
          currentState = STATE_ANOMALY;
          setLeds(false, false, true);
          triggerAlarmActuators(true);

          const char* reason = vib_anomaly ? "MEKANIK_TITRESIM_DIZILIMI" :
                               (sound_anomaly ? "AKUSTIK_RULMAN_SESI" : "TERMAL_ASIRI_ISINMA");
          float curVal     = vib_anomaly ? sr.vibration : (sound_anomaly ? sr.sound : sr.temperature);
          float meanVal    = vib_anomaly ? baseline.mean_vib : (sound_anomaly ? baseline.mean_sound : baseline.mean_temp);
          float upperLimit = vib_anomaly ? baseline.upper_vib : (sound_anomaly ? baseline.upper_sound : baseline.upper_temp);
          float zScore     = vib_anomaly ? z_vib : (sound_anomaly ? z_sound : z_temp);

          publishAlarm(reason, curVal, meanVal, upperLimit, zScore);
        }
      } else {
        consecutive_anomalies = 0;
      }

      if (currentMillis - lastMqttPubTime >= MQTT_PUB_INTERVAL) {
        lastMqttPubTime = currentMillis;
        publishTelemetry(sr, z_temp, z_vib, z_sound);
      }
    }
    else if (currentState == STATE_ANOMALY) {
      digitalWrite(PIN_LED_BLUE, !digitalRead(PIN_LED_BLUE));
      triggerAlarmActuators(true);

      float z_temp  = fabs(sr.temperature - baseline.mean_temp) / baseline.std_temp;
      float z_vib   = fabs(sr.vibration - baseline.mean_vib)     / baseline.std_vib;
      float z_sound = fabs(sr.sound - baseline.mean_sound)       / baseline.std_sound;

      if (currentMillis - lastMqttPubTime >= MQTT_PUB_INTERVAL) {
        lastMqttPubTime = currentMillis;
        publishTelemetry(sr, z_temp, z_vib, z_sound);
      }

      if (z_temp <= 2.5f && z_vib <= 2.5f && z_sound <= 2.5f) {
        consecutive_anomalies = 0;
        currentState = STATE_MONITORING;
        setLeds(false, true, false);
        triggerAlarmActuators(false);
      }
    }
  }
}

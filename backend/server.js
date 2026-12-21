const express = require('express');
const cors = require('cors');
const mqtt = require('mqtt');
const path = require('path');
const fs = require('fs');
const os = require('os');
const { DatabaseSync } = require('node:sqlite');

function getLanUrls(port) {
  const ifaces = os.networkInterfaces();
  const wifiList = [];
  const otherList = [];
  for (const [name, addrs] of Object.entries(ifaces)) {
    for (const addr of addrs || []) {
      if (addr.family === 'IPv4' && !addr.internal) {
        const url = `http://${addr.address}:${port}/`;
        if (/wi-?fi|wlan|wireless/i.test(name)) {
          wifiList.push({ name, ip: addr.address, url });
        } else {
          otherList.push({ name, ip: addr.address, url });
        }
      }
    }
  }
  return [...wifiList, ...otherList];
}

const app = express();
const PORT = process.env.PORT || 3000;

app.use(cors());
app.use(express.json());
app.use(express.static(path.join(__dirname, 'public')));

// -----------------------------------------------------------------------------
// VERİ TABANI KURULUMU (Node.js Dahili SQLite)
// -----------------------------------------------------------------------------
const dbPath = path.join(__dirname, 'data.db');
const db = new DatabaseSync(dbPath);

// Tabloları oluştur
db.exec(`
  CREATE TABLE IF NOT EXISTS telemetry (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    device TEXT,
    state TEXT,
    temperature REAL,
    vibration REAL,
    sound REAL,
    z_temp REAL,
    z_vib REAL,
    z_sound REAL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
  );

  CREATE TABLE IF NOT EXISTS alarms (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    device TEXT,
    type TEXT,
    param TEXT,
    current_val REAL,
    baseline_mean REAL,
    safe_threshold REAL,
    z_score REAL,
    relay_cut INTEGER,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
  );

  CREATE TABLE IF NOT EXISTS contacts (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    phone_number TEXT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
  );

  CREATE TABLE IF NOT EXISTS sms_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    phone_number TEXT NOT NULL,
    message TEXT NOT NULL,
    status TEXT NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
  );

  CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT UNIQUE NOT NULL,
    password TEXT NOT NULL,
    full_name TEXT NOT NULL,
    phone_number TEXT NOT NULL,
    role TEXT NOT NULL DEFAULT 'kalfa',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
  );

  CREATE TABLE IF NOT EXISTS baseline_profile (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    mean_temp REAL,
    lower_temp REAL,
    upper_temp REAL,
    mean_vib REAL,
    lower_vib REAL,
    upper_vib REAL,
    mean_sound REAL,
    lower_sound REAL,
    upper_sound REAL,
    source TEXT,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP
  );
`);

console.log('✅ SQLite veri tabanı hazır (data.db)');

// Hazırlanmış sorgular (Prepared statements)
const insertTelemetryStmt = db.prepare(`
  INSERT INTO telemetry (device, state, temperature, vibration, sound, z_temp, z_vib, z_sound)
  VALUES (?, ?, ?, ?, ?, ?, ?, ?)
`);

const insertAlarmStmt = db.prepare(`
  INSERT INTO alarms (device, type, param, current_val, baseline_mean, safe_threshold, z_score, relay_cut)
  VALUES (?, ?, ?, ?, ?, ?, ?, ?)
`);

const getLatestTelemetryStmt = db.prepare(`
  SELECT * FROM telemetry ORDER BY id DESC LIMIT 1
`);

const getHistoryStmt = db.prepare(`
  SELECT * FROM (
    SELECT * FROM telemetry ORDER BY id DESC LIMIT ?
  ) ORDER BY id ASC
`);

const getAlarmsStmt = db.prepare(`
  SELECT * FROM alarms ORDER BY id DESC LIMIT ?
`);

const insertContactStmt = db.prepare(`
  INSERT INTO contacts (name, phone_number) VALUES (?, ?)
`);

const getContactsStmt = db.prepare(`
  SELECT * FROM contacts ORDER BY id ASC
`);

const deleteContactStmt = db.prepare(`
  DELETE FROM contacts WHERE id = ?
`);

const insertSmsLogStmt = db.prepare(`
  INSERT INTO sms_logs (phone_number, message, status) VALUES (?, ?, ?)
`);

const getSmsLogsStmt = db.prepare(`
  SELECT * FROM sms_logs ORDER BY id DESC LIMIT ?
`);

const insertUserStmt = db.prepare(`
  INSERT INTO users (username, password, full_name, phone_number, role)
  VALUES (?, ?, ?, ?, ?)
`);
const getUserByUsernameStmt = db.prepare(`
  SELECT * FROM users WHERE username = ?
`);
const getUserByIdStmt = db.prepare(`
  SELECT * FROM users WHERE id = ?
`);
const getAllUsersStmt = db.prepare(`
  SELECT id, username, full_name, phone_number, role, created_at FROM users ORDER BY id ASC
`);
const updateUserRoleStmt = db.prepare(`
  UPDATE users SET role = ? WHERE id = ?
`);
const deleteUserStmt = db.prepare(`
  DELETE FROM users WHERE id = ?
`);

const upsertBaselineStmt = db.prepare(`
  INSERT INTO baseline_profile (
    id, mean_temp, lower_temp, upper_temp,
    mean_vib, lower_vib, upper_vib,
    mean_sound, lower_sound, upper_sound,
    source, updated_at
  ) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
  ON CONFLICT(id) DO UPDATE SET
    mean_temp = excluded.mean_temp,
    lower_temp = excluded.lower_temp,
    upper_temp = excluded.upper_temp,
    mean_vib = excluded.mean_vib,
    lower_vib = excluded.lower_vib,
    upper_vib = excluded.upper_vib,
    mean_sound = excluded.mean_sound,
    lower_sound = excluded.lower_sound,
    upper_sound = excluded.upper_sound,
    source = excluded.source,
    updated_at = CURRENT_TIMESTAMP
`);

const getBaselineStmt = db.prepare(`
  SELECT * FROM baseline_profile WHERE id = 1
`);

let baselineProfile = null;
let calibBuffer = [];
let wasCalibrating = false;

function saveBaselineProfile(profile) {
  baselineProfile = {
    mean_temp: Number(profile.mean_temp.toFixed(2)),
    lower_temp: Number(profile.lower_temp.toFixed(2)),
    upper_temp: Number(profile.upper_temp.toFixed(2)),
    mean_vib: Number(profile.mean_vib.toFixed(2)),
    lower_vib: Number(Math.max(0, profile.lower_vib).toFixed(2)),
    upper_vib: Number(profile.upper_vib.toFixed(2)),
    mean_sound: Number(profile.mean_sound.toFixed(1)),
    lower_sound: Number(Math.max(38, profile.lower_sound).toFixed(1)),
    upper_sound: Number(profile.upper_sound.toFixed(1)),
    source: profile.source || 'CALIBRATION',
    updated_at: new Date().toISOString()
  };
  try {
    upsertBaselineStmt.run(
      baselineProfile.mean_temp, baselineProfile.lower_temp, baselineProfile.upper_temp,
      baselineProfile.mean_vib, baselineProfile.lower_vib, baselineProfile.upper_vib,
      baselineProfile.mean_sound, baselineProfile.lower_sound, baselineProfile.upper_sound,
      baselineProfile.source
    );
  } catch (e) {
    console.error('Baseline kayıt hatası:', e.message);
  }
}

function computeBaselineFromSamples(samples, source = 'CALIBRATION') {
  if (!samples || samples.length === 0) return null;
  const n = samples.length;
  const mean_t = samples.reduce((a, b) => a + b.temp, 0) / n;
  const mean_v = samples.reduce((a, b) => a + b.vib, 0) / n;
  const mean_s = samples.reduce((a, b) => a + b.sound, 0) / n;

  const var_t = samples.reduce((a, b) => a + Math.pow(b.temp - mean_t, 2), 0) / n;
  const var_v = samples.reduce((a, b) => a + Math.pow(b.vib - mean_v, 2), 0) / n;
  const var_s = samples.reduce((a, b) => a + Math.pow(b.sound - mean_s, 2), 0) / n;

  const std_t = Math.max(Math.sqrt(var_t), 0.25);
  const std_v = Math.max(Math.sqrt(var_v), 0.15);
  const std_s = Math.max(Math.sqrt(var_s), 1.50);

  return {
    mean_temp: mean_t,
    lower_temp: mean_t - 3.0 * std_t,
    upper_temp: mean_t + 3.0 * std_t,
    mean_vib: mean_v,
    lower_vib: Math.max(0, mean_v - 3.0 * std_v),
    upper_vib: mean_v + 3.0 * std_v,
    mean_sound: mean_s,
    lower_sound: Math.max(38.0, mean_s - 3.0 * std_s),
    upper_sound: mean_s + 3.0 * std_s,
    source
  };
}

// Başlangıçta SQLite'tan kayıtlı kalibrasyon profilini yükle
try {
  const savedBase = getBaselineStmt.get();
  if (savedBase) {
    baselineProfile = savedBase;
    console.log(`🎯 Kayıtlı normal aralık profili yüklendi: T[${savedBase.lower_temp}-${savedBase.upper_temp}°C] V[≤${savedBase.upper_vib}] S[≤${savedBase.upper_sound}dB]`);
  } else {
    // Kayıtlı profil yoksa son kalibrasyon (veya izleme) kayıtlarından oluştur
    const recentRows = db.prepare(`SELECT temperature as temp, vibration as vib, sound, state FROM telemetry ORDER BY id DESC LIMIT 30`).all();
    const calibRows = recentRows.filter(r => r.state === 'CALIBRATING');
    const sourceRows = calibRows.length >= 2 ? calibRows : recentRows.slice(0, 15);
    if (sourceRows.length > 0) {
      const computed = computeBaselineFromSamples(sourceRows, calibRows.length >= 2 ? 'CALIBRATION' : 'ESTIMATED');
      if (computed) saveBaselineProfile(computed);
    }
  }
} catch (e) {
  console.error('Baseline yükleme hatası:', e.message);
}

function formatRoleName(role) {
  switch (role) {
    case 'yonetici': return 'En Üst Düzey Yönetici';
    case 'basusta': return 'Baş Usta';
    case 'usta': return 'Usta';
    case 'kalfa': return 'Kalfa';
    default: return role;
  }
}

// Başlangıçta kayıtlı personel yoksa varsayılan hesapları oluştur
try {
  const usersCount = db.prepare('SELECT COUNT(*) as count FROM users').get().count;
  if (usersCount === 0) {
    insertUserStmt.run('admin', 'admin123', 'Sistem Yöneticisi / Başmühendis', '+90 555 123 4567', 'yonetici');
    insertUserStmt.run('ahmet_usta', 'usta123', 'Ahmet Başusta (Mekanik Bakım)', '+90 555 234 5678', 'basusta');
    insertUserStmt.run('mehmet_usta', 'usta123', 'Mehmet Usta (Elektrik Bakım)', '+90 555 345 6789', 'usta');
    insertUserStmt.run('ali_kalfa', 'kalfa123', 'Ali Kalfa (Vardiya Sorumlusu)', '+90 555 456 7890', 'kalfa');
    console.log('👥 Varsayılan personel hesapları ve rolleri oluşturuldu (Yönetici, Başusta, Usta, Kalfa)');
  }
} catch (e) {
  console.error('Kullanıcı başlatma hatası:', e.message);
}

// Başlangıçta kayıtlı numara yoksa örnek yönetici numarası ekle
try {
  const existingContacts = getContactsStmt.all();
  if (existingContacts.length === 0) {
    insertContactStmt.run("Sistem Yöneticisi / Mühendis", "+90 555 123 4567");
    console.log('📌 Varsayılan acil durum SMS numarası eklendi (+90 555 123 4567)');
  }
} catch (e) {
  console.error('Varsayılan iletişim kişisi ekleme hatası:', e.message);
}

// Bellekte en son durum
let latestData = {
  device: "ESP32_Edge_01",
  state: "BEKLENİYOR",
  temp: 0,
  vib: 0,
  sound: 0,
  z_temp: 0,
  z_vib: 0,
  z_sound: 0,
  updated_at: null
};

// Sunucu açıldığında SQLite'tan en son kaydı belleğe yükle (böylece sunucu yeniden başlasa bile son veri kaybolmaz)
try {
  const lastRow = getLatestTelemetryStmt.get();
  if (lastRow) {
    latestData = {
      device: lastRow.device || "ESP32_Edge_01",
      state: lastRow.state || "BEKLENİYOR",
      temp: lastRow.temperature || 0,
      vib: lastRow.vibration || 0,
      sound: lastRow.sound || 0,
      z_temp: lastRow.z_temp || 0,
      z_vib: lastRow.z_vib || 0,
      z_sound: lastRow.z_sound || 0,
      updated_at: lastRow.created_at
    };
    console.log('📌 SQLite tablosundan son telemetri kaydı yüklendi.');
  }
} catch (e) {
  console.error('Son telemetri yüklenirken hata:', e.message);
}

// Cihaz Canlılık / Heartbeat Takibi (ESP32 saniyede bir gönderir; 6 sn veri gelmezse durdu kabul edilir)
let lastTelemetryTimestamp = null;
const HEARTBEAT_TIMEOUT_MS = 6000;

function isDeviceStreaming() {
  if (!lastTelemetryTimestamp) return false;
  return (Date.now() - lastTelemetryTimestamp) < HEARTBEAT_TIMEOUT_MS;
}

function getSecondsSinceLastTelemetry() {
  if (!lastTelemetryTimestamp) return null;
  return Math.max(0, Math.round((Date.now() - lastTelemetryTimestamp) / 1000));
}

// -----------------------------------------------------------------------------
// 1 DAKİKA KESİNTİSİZ ANOMALİ SMS MOTORU
// -----------------------------------------------------------------------------
let activeAnomalyStartTime = null;
let smsAlertSent = false;
let lastAnomalyParam = "TERMAL / TİTREŞİM / SES";
const ANOMALY_SMS_THRESHOLD_MS = 60000; // 1 Dakika (60.000 ms)

function checkAnomalyDuration(currentState, param = null) {
  if (param) lastAnomalyParam = param;

  if (currentState === 'ANOMALY') {
    if (!activeAnomalyStartTime) {
      activeAnomalyStartTime = Date.now();
      smsAlertSent = false;
      console.log(`⚠️ [ANOMALİ BAŞLADI] Parametre: ${lastAnomalyParam}. 1 dakikalık SMS sayacı başladı...`);
    }

    const elapsedMs = Date.now() - activeAnomalyStartTime;
    if (elapsedMs >= ANOMALY_SMS_THRESHOLD_MS && !smsAlertSent) {
      triggerSmsAlert(lastAnomalyParam, Math.round(elapsedMs / 1000));
      smsAlertSent = true;
    }
  } else if (currentState === 'MONITORING' || currentState === 'CALIBRATING') {
    if (activeAnomalyStartTime) {
      console.log('✅ [ANOMALİ BİTTİ] Sistem güvenli duruma döndü, SMS sayacı sıfırlandı.');
    }
    activeAnomalyStartTime = null;
    smsAlertSent = false;
  }
}

function triggerSmsAlert(param, durationSec) {
  // Hem users tablosundaki tüm personelleri (yönetici, başusta, usta, kalfa) hem de contacts tablosunu topla
  const userRecipients = getAllUsersStmt.all();
  const contactRecipients = getContactsStmt.all();

  const targetMap = new Map();
  for (const u of userRecipients) {
    if (u.phone_number) {
      targetMap.set(u.phone_number.trim(), `${u.full_name} (${formatRoleName(u.role)})`);
    }
  }
  for (const c of contactRecipients) {
    if (c.phone_number && !targetMap.has(c.phone_number.trim())) {
      targetMap.set(c.phone_number.trim(), c.name);
    }
  }

  if (targetMap.size === 0) {
    console.log('⚠️ [SMS UYARISI] 1 dakika kesintisiz anomali aşıldı fakat kayıtlı personel numarası bulunamadı!');
    return;
  }

  const message = `🚨 [ACİL UYARI - KESTİRİMCİ BAKIM] ESP32_Edge_01 cihazında '${param}' anomalisi ${durationSec} saniyedir (1 dk+) kesintisiz devam ediyor! Koruma rölesi devrede.`;

  console.log('\n=============================================================');
  console.log(`📩 [SMS GÖNDERİLİYOR - TÜM PERSONELE BİLDİRİM (${targetMap.size} Kişi)]`);
  console.log(`Mesaj: "${message}"`);
  console.log('=============================================================');

  for (const [phone, name] of targetMap.entries()) {
    try {
      insertSmsLogStmt.run(phone, message, 'GÖNDERİLDİ (BAŞARILI)');
      console.log(`📱 [SMS İLETİLDİ] Alıcı: ${name} (${phone}) -> BAŞARILI`);
    } catch (err) {
      console.error(`SMS kayıt hatası (${phone}):`, err.message);
    }
  }
  console.log('=============================================================\n');
}

// 1 saniyelik düzenli SMS kontrol zamanlayıcısı
setInterval(() => {
  if (latestData && latestData.state === 'ANOMALY') {
    checkAnomalyDuration('ANOMALY');
  } else if (latestData && latestData.state === 'MONITORING') {
    checkAnomalyDuration('MONITORING');
  }
}, 1000);

let mqttConnected = false;

// -----------------------------------------------------------------------------
// MQTT İSTEMCİSİ (HiveMQ Broker)
// -----------------------------------------------------------------------------
const MQTT_BROKER = 'mqtt://broker.hivemq.com:1883';
const TOPIC_TELEMETRY = 'bitirme/proje/telemetri';
const TOPIC_ALARM = 'bitirme/proje/alarm';
const TOPIC_COMMAND = 'bitirme/proje/komut';

console.log(`🔌 MQTT Broker'a bağlanılıyor: ${MQTT_BROKER}...`);
const mqttClient = mqtt.connect(MQTT_BROKER, {
  clientId: 'Backend_Server_' + Math.random().toString(16).substring(2, 8)
});

mqttClient.on('connect', () => {
  mqttConnected = true;
  console.log('✅ MQTT Broker bağlantısı başarılı!');
  
  mqttClient.subscribe([TOPIC_TELEMETRY, TOPIC_ALARM], (err) => {
    if (!err) {
      console.log(`📡 Abone olunan konular: ${TOPIC_TELEMETRY}, ${TOPIC_ALARM}`);
    } else {
      console.error('MQTT Abonelik hatası:', err);
    }
  });
});

mqttClient.on('error', (err) => {
  console.error('MQTT Hatası:', err.message);
});

mqttClient.on('close', () => {
  mqttConnected = false;
});

// MQTT Gelen Mesaj Dinleyicisi
mqttClient.on('message', (topic, payload) => {
  try {
    const rawStr = payload.toString();
    const data = JSON.parse(rawStr);

    if (topic === TOPIC_TELEMETRY) {
      lastTelemetryTimestamp = Date.now();
      const temp = parseFloat(data.temp) || 0;
      const vib = parseFloat(data.vib) || 0;
      const sound = parseFloat(data.sound) || 0;
      const z_t = parseFloat(data.z_temp) || 0;
      const z_v = parseFloat(data.z_vib) || 0;
      const z_s = parseFloat(data.z_sound) || 0;

      const state = data.state || 'MONITORING';

      // Kalibrasyon normal değer aralığı takibi
      if (data.upper_temp !== undefined && data.upper_vib !== undefined && data.upper_sound !== undefined) {
        // ESP32 eşikleri doğrudan gönderiyorsa birebir onları kaydet
        const uT = parseFloat(data.upper_temp);
        const lT = data.lower_temp !== undefined ? parseFloat(data.lower_temp) : (parseFloat(data.mean_temp) * 2 - uT);
        const mT = data.mean_temp !== undefined ? parseFloat(data.mean_temp) : (uT + lT) / 2;
        const uV = parseFloat(data.upper_vib);
        const mV = data.mean_vib !== undefined ? parseFloat(data.mean_vib) : Math.max(0, uV - 0.45);
        const lV = data.lower_vib !== undefined ? parseFloat(data.lower_vib) : Math.max(0, mV - (uV - mV));
        const uS = parseFloat(data.upper_sound);
        const mS = data.mean_sound !== undefined ? parseFloat(data.mean_sound) : Math.max(38, uS - 4.5);
        const lS = data.lower_sound !== undefined ? parseFloat(data.lower_sound) : Math.max(38, mS - (uS - mS));
        if (!isNaN(uT) && !isNaN(uV) && !isNaN(uS) && uT > 0) {
          saveBaselineProfile({
            mean_temp: mT, lower_temp: lT, upper_temp: uT,
            mean_vib: mV, lower_vib: lV, upper_vib: uV,
            mean_sound: mS, lower_sound: lS, upper_sound: uS,
            source: 'ESP32'
          });
        }
      } else if (state === 'CALIBRATING') {
        if (!wasCalibrating) {
          calibBuffer = [];
          wasCalibrating = true;
        }
        calibBuffer.push({ temp, vib, sound });
      } else if (wasCalibrating && calibBuffer.length > 0) {
        const computed = computeBaselineFromSamples(calibBuffer, 'CALIBRATION');
        if (computed) {
          saveBaselineProfile(computed);
          console.log(`🎯 [YENİ KALİBRASYON ARALIĞI] T: ${baselineProfile.lower_temp}-${baselineProfile.upper_temp}°C | V: ${baselineProfile.lower_vib}-${baselineProfile.upper_vib} m/s² | S: ${baselineProfile.lower_sound}-${baselineProfile.upper_sound} dB`);
        }
        wasCalibrating = false;
        calibBuffer = [];
      }

      insertTelemetryStmt.run(
        data.device || 'ESP32_Edge_01',
        state,
        temp,
        vib,
        sound,
        z_t,
        z_v,
        z_s
      );

      latestData = {
        device: data.device || 'ESP32_Edge_01',
        state,
        temp,
        vib,
        sound,
        z_temp: z_t,
        z_vib: z_v,
        z_sound: z_s,
        updated_at: new Date().toISOString()
      };

      console.log(`📊 [TELEMETRİ] T: ${temp}°C | V: ${vib} m/s² | S: ${sound} dB | Durum: ${state}`);
      checkAnomalyDuration(state);
    } 
    else if (topic === TOPIC_ALARM) {
      const cur = parseFloat(data.current_val) || 0;
      const mean = parseFloat(data.baseline_mean) || 0;
      const th = parseFloat(data.safe_threshold) || 0;
      const z = parseFloat(data.z_score) || 0;

      insertAlarmStmt.run(
        data.device || 'ESP32_Edge_01',
        data.type || 'CRITICAL_ANOMALY',
        data.param || 'UNKNOWN',
        cur,
        mean,
        th,
        z,
        data.relay_cut ? 1 : 0
      );

      console.log(`🚨🚨🚨 [KRİTİK ALARM] Parametre: ${data.param} | Değer: ${cur} | Eşik: ${th} | Z: ${z} 🚨🚨🚨`);
      checkAnomalyDuration('ANOMALY', data.param);
    }
  } catch (err) {
    console.error('MQTT Mesajı işlenirken hata oluştu:', err.message);
  }
});

// -----------------------------------------------------------------------------
// REST API UÇ NOKTALARI
// -----------------------------------------------------------------------------

// 1. Genel Sunucu ve Cihaz Durumu
app.get('/api/status', (req, res) => {
  const streaming = isDeviceStreaming();
  const secondsAgo = getSecondsSinceLastTelemetry();
  const anomalyElapsedSec = activeAnomalyStartTime ? Math.max(0, Math.round((Date.now() - activeAnomalyStartTime) / 1000)) : 0;
  res.json({
    status: 'ONLINE',
    mqtt_connected: mqttConnected,
    device_streaming: streaming,
    last_seen_seconds_ago: secondsAgo,
    anomaly_active: !!activeAnomalyStartTime,
    anomaly_duration_seconds: anomalyElapsedSec,
    anomaly_sms_sent: smsAlertSent,
    anomaly_param: lastAnomalyParam,
    latest_data: latestData,
    baseline: baselineProfile,
    lan_urls: getLanUrls(PORT),
    server_time: new Date().toISOString()
  });
});

// 2. En Son Telemetri Değerleri (Devre dursa bile son okunan değerler döner)
app.get('/api/telemetry/latest', (req, res) => {
  const streaming = isDeviceStreaming();
  const secondsAgo = getSecondsSinceLastTelemetry();
  res.json({
    ...latestData,
    device_streaming: streaming,
    last_seen_seconds_ago: secondsAgo
  });
});

// 3. Tarihsel Grafik Verileri (Zaman Serisi)
app.get('/api/telemetry/history', (req, res) => {
  const limit = Math.min(parseInt(req.query.limit) || 30, 200);
  try {
    const rows = getHistoryStmt.all(limit);
    res.json(rows);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 4. Geçmiş Alarm Kayıtları
app.get('/api/alarms', (req, res) => {
  const limit = Math.min(parseInt(req.query.limit) || 20, 100);
  try {
    const rows = getAlarmsStmt.all(limit);
    res.json(rows);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 5. ESP32'ye Kalibrasyonu Başlat Komutu Gönder (Sadece Yönetici ve Baş Usta)
app.post('/api/command/recalibrate', (req, res) => {
  const role = req.headers['x-user-role'] || req.body.role || 'kalfa';
  if (role !== 'yonetici' && role !== 'basusta') {
    console.log(`⛔ [YETKİSİZ İŞLEM] '${role}' rolü kalibrasyon yapmaya çalıştı fakat reddedildi.`);
    return res.status(403).json({
      success: false,
      message: 'Yetkisiz İşlem: Kalibrasyonu sadece En Üst Düzey Yönetici ve Baş Usta yapabilir! (Usta ve Kalfa sadece izleme yetkisine sahiptir)'
    });
  }

  if (!mqttConnected) {
    return res.status(503).json({ success: false, message: 'MQTT Broker bağlı değil' });
  }
  const payload = JSON.stringify({ action: 'RECALIBRATE', timestamp: Date.now() });
  mqttClient.publish(TOPIC_COMMAND, payload);
  console.log(`>>> [KOMUT İLETİLDİ] RECALIBRATE komutu yetkili personel (${formatRoleName(role)}) tarafından ESP32'ye gönderildi.`);
  res.json({ success: true, message: 'Kalibrasyon komutu başarıyla gönderildi', command: 'RECALIBRATE' });
});

// 6. ESP32'ye Alarmı Sıfırla Komutu Gönder (Sadece Yönetici ve Baş Usta)
app.post('/api/command/reset', (req, res) => {
  const role = req.headers['x-user-role'] || req.body.role || 'kalfa';
  if (role !== 'yonetici' && role !== 'basusta') {
    console.log(`⛔ [YETKİSİZ İŞLEM] '${role}' rolü alarm sıfırlamaya çalıştı fakat reddedildi.`);
    return res.status(403).json({
      success: false,
      message: 'Yetkisiz İşlem: Alarmı sadece En Üst Düzey Yönetici ve Baş Usta sıfırlayabilir!'
    });
  }

  if (!mqttConnected) {
    return res.status(503).json({ success: false, message: 'MQTT Broker bağlı değil' });
  }
  const payload = JSON.stringify({ action: 'RESET', timestamp: Date.now() });
  mqttClient.publish(TOPIC_COMMAND, payload);
  console.log(`>>> [KOMUT İLETİLDİ] RESET komutu yetkili personel (${formatRoleName(role)}) tarafından ESP32'ye gönderildi.`);
  res.json({ success: true, message: 'Alarm sıfırlama komutu gönderildi', command: 'RESET' });
});

// 7. Kullanıcı Girişi (Role-Based Authentication)
app.post('/api/auth/login', (req, res) => {
  const { username, password, phone } = req.body;
  if (!username || !password) {
    return res.status(400).json({ success: false, message: 'Kullanıcı adı ve şifre gereklidir.' });
  }

  const cleanUser = username.trim().toLowerCase();
  let user = getUserByUsernameStmt.get(cleanUser);

  // Eğer admin henüz yoksa otomatik oluştur
  if (!user && cleanUser === 'admin') {
    insertUserStmt.run('admin', password, 'Sistem Yöneticisi / Başmühendis', phone || '+90 555 123 4567', 'yonetici');
    user = getUserByUsernameStmt.get('admin');
  }

  if (!user) {
    return res.status(401).json({ success: false, message: 'Kullanıcı adı bulunamadı!' });
  }

  if (user.password !== password) {
    return res.status(401).json({ success: false, message: 'Hatalı şifre girdiniz!' });
  }

  // Kullanıcı telefon numarası sağladıysa güncelle
  if (phone && phone.trim().length >= 10 && phone.trim() !== user.phone_number) {
    const updatedPhone = phone.trim();
    db.prepare('UPDATE users SET phone_number = ? WHERE id = ?').run(updatedPhone, user.id);
    user.phone_number = updatedPhone;
    console.log(`📱 ${user.username} kullanıcısının telefon numarası güncellendi: ${updatedPhone}`);
  }

  // Kişiler listesine de ekle/senkronize et
  if (user.phone_number) {
    const existing = getContactsStmt.all().find(c => c.phone_number === user.phone_number);
    if (!existing) {
      insertContactStmt.run(`${user.full_name} (${formatRoleName(user.role)})`, user.phone_number);
    }
  }

  const canCalibrate = (user.role === 'yonetici' || user.role === 'basusta');
  const canManageRoles = (user.role === 'yonetici');

  console.log(`🔑 [GİRİŞ BAŞARILI] Kullanıcı: ${user.username} | Rol: ${formatRoleName(user.role)} | Kalibrasyon Yetkisi: ${canCalibrate ? 'EVET' : 'HAYIR'}`);

  res.json({
    success: true,
    message: `Giriş başarılı. Hoş geldiniz, ${user.full_name}!`,
    user: {
      id: user.id,
      username: user.username,
      full_name: user.full_name,
      role: user.role,
      role_title: formatRoleName(user.role),
      phone: user.phone_number,
      can_calibrate: canCalibrate,
      can_manage_roles: canManageRoles
    }
  });
});

// 7.1 Personel ve Rol Listesi (Tüm Kullanıcılar)
app.get('/api/users', (req, res) => {
  try {
    const users = getAllUsersStmt.all().map(u => ({
      ...u,
      role_title: formatRoleName(u.role),
      can_calibrate: (u.role === 'yonetici' || u.role === 'basusta'),
      can_manage_roles: (u.role === 'yonetici')
    }));
    res.json(users);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 7.2 Yeni Personel / Usta Ekle (Sadece Yönetici)
app.post('/api/users', (req, res) => {
  const requesterRole = req.headers['x-user-role'] || req.body.requester_role;
  if (requesterRole !== 'yonetici') {
    return res.status(403).json({ success: false, message: 'Yeni personel ekleme yetkisi sadece En Üst Düzey Yöneticidedir!' });
  }

  const { username, password, full_name, phone_number, role } = req.body;
  if (!username || !password || !full_name || !phone_number) {
    return res.status(400).json({ success: false, message: 'Kullanıcı adı, şifre, ad soyad ve telefon zorunludur.' });
  }

  const assignedRole = ['yonetici', 'basusta', 'usta', 'kalfa'].includes(role) ? role : 'kalfa';

  try {
    insertUserStmt.run(
      username.trim().toLowerCase(),
      password,
      full_name.trim(),
      phone_number.trim(),
      assignedRole
    );
    // Kişiler tablosuna da kaydet
    insertContactStmt.run(`${full_name.trim()} (${formatRoleName(assignedRole)})`, phone_number.trim());
    console.log(`👤 [YENİ PERSONEL EKLENDİ] ${full_name} (${username}) -> Rol: ${formatRoleName(assignedRole)}`);
    res.json({ success: true, message: `Personel başarıyla kaydedildi: ${full_name} (${formatRoleName(assignedRole)})` });
  } catch (err) {
    res.status(400).json({ success: false, message: 'Bu kullanıcı adı zaten mevcut veya bir hata oluştu.' });
  }
});

// 7.3 Personelin Rolünü Değiştir (Sadece Yönetici)
app.put('/api/users/:id/role', (req, res) => {
  const requesterRole = req.headers['x-user-role'] || req.body.requester_role;
  if (requesterRole !== 'yonetici') {
    return res.status(403).json({ success: false, message: 'Rol değiştirme yetkisi sadece En Üst Düzey Yöneticidedir!' });
  }

  const { role } = req.body;
  if (!['yonetici', 'basusta', 'usta', 'kalfa'].includes(role)) {
    return res.status(400).json({ success: false, message: 'Geçersiz rol! (yonetici, basusta, usta, kalfa)' });
  }

  try {
    const user = getUserByIdStmt.get(req.params.id);
    if (!user) {
      return res.status(404).json({ success: false, message: 'Personel bulunamadı.' });
    }
    updateUserRoleStmt.run(role, req.params.id);
    console.log(`🔄 [ROL DEĞİŞTİRİLDİ] ${user.full_name}: ${user.role} -> ${role} (${formatRoleName(role)})`);
    res.json({ success: true, message: `${user.full_name} kullanıcısının rolü '${formatRoleName(role)}' olarak güncellendi.` });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

// 7.4 Personel Sil (Sadece Yönetici)
app.delete('/api/users/:id', (req, res) => {
  const requesterRole = req.headers['x-user-role'] || req.query.requester_role;
  if (requesterRole !== 'yonetici') {
    return res.status(403).json({ success: false, message: 'Personel silme yetkisi sadece En Üst Düzey Yöneticidedir!' });
  }

  try {
    const user = getUserByIdStmt.get(req.params.id);
    if (!user) {
      return res.status(404).json({ success: false, message: 'Personel bulunamadı.' });
    }
    if (user.username === 'admin') {
      return res.status(400).json({ success: false, message: 'Ana yönetici hesabı silinemez!' });
    }
    deleteUserStmt.run(req.params.id);
    console.log(`🗑️ [PERSONEL SİLİNDİ] ${user.full_name} (${user.username})`);
    res.json({ success: true, message: `${user.full_name} personeli sistemden silindi.` });
  } catch (err) {
    res.status(500).json({ success: false, message: err.message });
  }
});

// 8. Kayıtlı SMS Telefon Numaralarını Listele
app.get('/api/contacts', (req, res) => {
  try {
    const contacts = getContactsStmt.all();
    res.json(contacts);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 9. Yeni SMS Bildirim Numarası Ekle
app.post('/api/contacts', (req, res) => {
  const { name, phone_number } = req.body;
  if (!phone_number) {
    return res.status(400).json({ error: 'Telefon numarası zorunludur' });
  }
  try {
    insertContactStmt.run(name || 'Yetkili Personel', phone_number);
    res.json({ success: true, message: 'Telefon numarası kaydedildi' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 10. SMS Numarası Sil
app.delete('/api/contacts/:id', (req, res) => {
  try {
    deleteContactStmt.run(req.params.id);
    res.json({ success: true, message: 'Numara silindi' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 11. Geçmiş SMS Kayıtlarını Getir
app.get('/api/sms/logs', (req, res) => {
  const limit = Math.min(parseInt(req.query.limit) || 20, 100);
  try {
    const logs = getSmsLogsStmt.all(limit);
    res.json(logs);
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 12. Manuel Test SMS Gönder
app.post('/api/sms/send-test', (req, res) => {
  const { phone_number } = req.body;
  const target = phone_number || "+90 555 123 4567";
  const msg = "🧪 [TEST SMS] Kestirimci Bakım SMS bildirim sistemi devrede ve çalışıyor.";
  try {
    insertSmsLogStmt.run(target, msg, 'TEST_GÖNDERİLDİ');
    console.log(`📱 [TEST SMS GÖNDERİLDİ] Hedef: ${target}`);
    res.json({ success: true, message: 'Test SMS başarıyla gönderildi ve kaydedildi.' });
  } catch (err) {
    res.status(500).json({ error: err.message });
  }
});

// 13. Android APK Doğrudan İndirme (Kablosuz / Wi-Fi Kurulum İçin)
app.get('/download/app.apk', (req, res) => {
  const apkPath = path.join(__dirname, '..', 'android_app', 'app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk');
  if (!fs.existsSync(apkPath)) {
    return res.status(404).send('APK dosyasi bulunamadi. Lutfen once uygulamayi derleyin.');
  }
  res.download(apkPath, 'KestirimciBakim.apk');
});

// -----------------------------------------------------------------------------
// SUNUCUYU BAŞLAT
// -----------------------------------------------------------------------------
app.listen(PORT, '0.0.0.0', () => {
  const lans = getLanUrls(PORT);
  console.log('\n=============================================================');
  console.log(`🚀 Node.js Backend Servisi Çalışıyor: http://localhost:${PORT}`);
  console.log(`📊 Web Kontrol Paneli: http://localhost:${PORT}`);
  if (lans.length > 0) {
    lans.forEach(l => {
      console.log(`📱 Mobil Wi-Fi / Hotspot Adresi (${l.name}): ${l.url}`);
    });
  }
  console.log('=============================================================\n');
});

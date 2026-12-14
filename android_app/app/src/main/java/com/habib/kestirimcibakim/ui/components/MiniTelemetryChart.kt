package com.habib.kestirimcibakim.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habib.kestirimcibakim.data.model.TelemetryData
import com.habib.kestirimcibakim.ui.theme.*

enum class ChartMetric(val label: String, val unit: String, val color: Color) {
    ALL("Tümü", "", Color(0xFF38BDF8)),
    TEMP("Sıcaklık", "°C", AccentBlue),
    VIB("Titreşim", "m/s²", AccentPurple),
    SOUND("Ses", "dB", AccentAmber)
}

@Composable
fun MiniTelemetryChart(
    modifier: Modifier = Modifier,
    history: List<TelemetryData>
) {
    var selectedMetric by remember { mutableStateOf(ChartMetric.ALL) }

    val safeHistory = remember(history) {
        if (history.size == 1) listOf(history.first(), history.first()) else history
    }

    val latest = safeHistory.lastOrNull()
    val curTemp = latest?.effectiveTemp ?: 0f
    val curVib = latest?.effectiveVib ?: 0f
    val curSound = latest?.effectiveSound ?: 0f

    CardDark.let { _ ->
        Box(
            modifier = modifier
                .background(CardDark, RoundedCornerShape(16.dp))
                .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column {
                // 1. Başlık & Filtre Tabları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Canlı Zaman Serisi Grafiği",
                        color = TextMain,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (safeHistory.isNotEmpty()) "Son ${safeHistory.size} kayıt" else "Bekleniyor",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Metrik Değiştirme Butonları (Tam Genişlik 4 Buton)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ChartMetric.values().forEach { metric ->
                        val isSelected = selectedMetric == metric
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) metric.color.copy(alpha = 0.25f) else Color.Transparent)
                                .border(
                                    width = if (isSelected) 1.dp else 0.dp,
                                    color = if (isSelected) metric.color else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { selectedMetric = metric }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = metric.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) metric.color else TextMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2. Canlı Değer Özeti Şeridi
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF131D31))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetricChip(
                        label = "Sıcaklık",
                        value = String.format("%.1f °C", curTemp),
                        color = AccentBlue,
                        isHighlighted = selectedMetric == ChartMetric.ALL || selectedMetric == ChartMetric.TEMP
                    )
                    MetricChip(
                        label = "Titreşim",
                        value = String.format("%.2f m/s²", curVib),
                        color = AccentPurple,
                        isHighlighted = selectedMetric == ChartMetric.ALL || selectedMetric == ChartMetric.VIB
                    )
                    MetricChip(
                        label = "Ses",
                        value = String.format("%.1f dB", curSound),
                        color = AccentAmber,
                        isHighlighted = selectedMetric == ChartMetric.ALL || selectedMetric == ChartMetric.SOUND
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3. Grafik Alanı
                if (safeHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "📡", fontSize = 24.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Canlı telemetri verisi bekleniyor...",
                                color = TextMuted,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                } else {
                    val tempData = safeHistory.map { it.effectiveTemp }
                    val vibData = safeHistory.map { it.effectiveVib }
                    val soundData = safeHistory.map { it.effectiveSound }

                    val (tempMin, tempMax) = getDynamicRange(tempData, 20f, 40f)
                    val (vibMin, vibMax) = getDynamicRange(vibData, 5f, 20f)
                    val (soundMin, soundMax) = getDynamicRange(soundData, 30f, 80f)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height

                            // Yatay Kılavuz Çizgileri (Grid)
                            for (i in 0..4) {
                                val y = h * (i / 4f)
                                drawLine(
                                    color = Color(0x1F94A3B8),
                                    start = Offset(0f, y),
                                    end = Offset(w, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            when (selectedMetric) {
                                ChartMetric.ALL -> {
                                    // 3 metriği de akıllı bağıl normalizasyonla çiz
                                    drawMetricSeries(tempData, tempMin, tempMax, AccentBlue, w, h, fill = false)
                                    drawMetricSeries(vibData, vibMin, vibMax, AccentPurple, w, h, fill = false)
                                    drawMetricSeries(soundData, soundMin, soundMax, AccentAmber, w, h, fill = false)
                                }
                                ChartMetric.TEMP -> {
                                    drawMetricSeries(tempData, tempMin, tempMax, AccentBlue, w, h, fill = true)
                                }
                                ChartMetric.VIB -> {
                                    drawMetricSeries(vibData, vibMin, vibMax, AccentPurple, w, h, fill = true)
                                }
                                ChartMetric.SOUND -> {
                                    drawMetricSeries(soundData, soundMin, soundMax, AccentAmber, w, h, fill = true)
                                }
                            }
                        }

                        // Y Eksen Değer Etiketleri (Seçili metriğe göre)
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = 2.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            val topLabel = when (selectedMetric) {
                                ChartMetric.TEMP -> String.format("%.1f °C", tempMax)
                                ChartMetric.VIB -> String.format("%.2f m/s²", vibMax)
                                ChartMetric.SOUND -> String.format("%.0f dB", soundMax)
                                ChartMetric.ALL -> "Max"
                            }
                            val midLabel = when (selectedMetric) {
                                ChartMetric.TEMP -> String.format("%.1f °C", (tempMax + tempMin) / 2)
                                ChartMetric.VIB -> String.format("%.2f m/s²", (vibMax + vibMin) / 2)
                                ChartMetric.SOUND -> String.format("%.0f dB", (soundMax + soundMin) / 2)
                                ChartMetric.ALL -> "Ort"
                            }
                            val botLabel = when (selectedMetric) {
                                ChartMetric.TEMP -> String.format("%.1f °C", tempMin)
                                ChartMetric.VIB -> String.format("%.2f m/s²", vibMin)
                                ChartMetric.SOUND -> String.format("%.0f dB", soundMin)
                                ChartMetric.ALL -> "Min"
                            }

                            AxisTag(topLabel)
                            AxisTag(midLabel)
                            AxisTag(botLabel)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 4. Alt Bilgi / Zaman
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "◀ Eski",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Canlı Zaman Akışı",
                        color = Color(0xFF64748B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Şimdi (En Son) ▶",
                        color = AccentGreen,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun getDynamicRange(values: List<Float>, defaultMin: Float, defaultMax: Float): Pair<Float, Float> {
    if (values.isEmpty()) return defaultMin to defaultMax
    val min = values.minOrNull() ?: defaultMin
    val max = values.maxOrNull() ?: defaultMax
    val diff = max - min

    // Değerler sabitse (örn: hepsi 33.0 ise) ortalamanın etrafında net boşluk bırak
    return if (diff < 0.5f) {
        val pad = if (max == 0f) 5f else kotlin.math.max(max * 0.1f, 3f)
        (min - pad) to (max + pad)
    } else {
        val pad = diff * 0.18f
        (min - pad) to (max + pad)
    }
}

private fun DrawScope.drawMetricSeries(
    data: List<Float>,
    minVal: Float,
    maxVal: Float,
    color: Color,
    width: Float,
    height: Float,
    fill: Boolean
) {
    if (data.isEmpty()) return
    val stepX = width / (data.size - 1).coerceAtLeast(1)
    val path = Path()
    val fillPath = Path()

    var lastX = 0f
    var lastY = height / 2f

    data.forEachIndexed { i, value ->
        val range = (maxVal - minVal).coerceAtLeast(0.001f)
        val norm = ((value - minVal) / range).coerceIn(0.04f, 0.96f)
        val x = i * stepX
        val y = height - (norm * height)

        if (i == 0) {
            path.moveTo(x, y)
            fillPath.moveTo(x, height)
            fillPath.lineTo(x, y)
        } else {
            path.lineTo(x, y)
            fillPath.lineTo(x, y)
        }

        lastX = x
        lastY = y

        // Nokta çiz
        drawCircle(
            color = color,
            radius = 2.8.dp.toPx(),
            center = Offset(x, y)
        )
    }

    // Dolgu çiz
    if (fill) {
        fillPath.lineTo(lastX, height)
        fillPath.close()
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.02f)),
                startY = 0f,
                endY = height
            )
        )
    }

    // Ana çizgi
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 2.5.dp.toPx())
    )

    // En son noktaya parlama / hare efekti
    drawCircle(
        color = color.copy(alpha = 0.35f),
        radius = 7.dp.toPx(),
        center = Offset(lastX, lastY)
    )
    drawCircle(
        color = Color.White,
        radius = 3.5.dp.toPx(),
        center = Offset(lastX, lastY)
    )
}

@Composable
private fun MetricChip(
    label: String,
    value: String,
    color: Color,
    isHighlighted: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (isHighlighted) color else Color.Gray)
        )
        Column {
            Text(
                text = label,
                color = if (isHighlighted) TextMuted else Color(0xFF64748B),
                fontSize = 9.5.sp
            )
            Text(
                text = value,
                color = if (isHighlighted) color else Color(0xFF94A3B8),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun AxisTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCC0F172A))
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = Color(0xFF94A3B8),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habib.kestirimcibakim.data.model.BaselineProfile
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
    history: List<TelemetryData>,
    baseline: BaselineProfile? = null,
    isCalibrating: Boolean = false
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

                Spacer(modifier = Modifier.height(10.dp))

                // 2.5 Tek Sensör Normal Aralık Bilgi Şeridi
                val activeBounds: Pair<Float, Float>? = when (selectedMetric) {
                    ChartMetric.TEMP -> if (baseline?.lowerTemp != null && baseline.upperTemp != null)
                        baseline.lowerTemp to baseline.upperTemp else null
                    ChartMetric.VIB -> if (baseline?.lowerVib != null && baseline.upperVib != null)
                        baseline.lowerVib to baseline.upperVib else null
                    ChartMetric.SOUND -> if (baseline?.lowerSound != null && baseline.upperSound != null)
                        baseline.lowerSound to baseline.upperSound else null
                    ChartMetric.ALL -> null
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isCalibrating -> Color(0x1F38BDF8)
                                activeBounds != null -> Color(0x1F22C55E)
                                else -> Color(0xFF0F172A)
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = when {
                                isCalibrating -> Color(0x5538BDF8)
                                activeBounds != null -> Color(0x5522C55E)
                                else -> CardBorder
                            },
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    val hintText = when {
                        isCalibrating -> "🔄 Kalibrasyon yapılıyor — normal aralık bandı hesaplanıyor..."
                        activeBounds != null -> {
                            val fmt = if (selectedMetric == ChartMetric.VIB) "%.2f" else "%.1f"
                            "✅ Normal Bant: ${String.format(fmt, activeBounds.first)} – ${String.format(fmt, activeBounds.second)} ${selectedMetric.unit}  (Üst Eşik: Kırmızı Çizgi)"
                        }
                        selectedMetric == ChartMetric.ALL -> "💡 Normal aralık bandını görmek için yukarıdan tek bir sensör seçin"
                        else -> "ℹ️ Normal aralık için kalibrasyon bekleniyor"
                    }
                    Text(
                        text = hintText,
                        color = when {
                            isCalibrating -> AccentBlue
                            activeBounds != null -> Color(0xFF86EFAC)
                            else -> TextMuted
                        },
                        fontSize = 10.5.sp,
                        fontWeight = if (activeBounds != null) FontWeight.SemiBold else FontWeight.Normal,
                        fontFamily = if (activeBounds != null) FontFamily.Monospace else FontFamily.Default
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3. Grafik Alanı
                if (safeHistory.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp),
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

                    val (tempMin, tempMax) = getDynamicRangeWithBaseline(
                        tempData,
                        if (selectedMetric == ChartMetric.TEMP) activeBounds?.first else null,
                        if (selectedMetric == ChartMetric.TEMP) activeBounds?.second else null,
                        20f, 40f, 0.6f
                    )
                    val (vibMin, vibMax) = getDynamicRangeWithBaseline(
                        vibData,
                        if (selectedMetric == ChartMetric.VIB) activeBounds?.first else null,
                        if (selectedMetric == ChartMetric.VIB) activeBounds?.second else null,
                        5f, 20f, 0.3f
                    )
                    val (soundMin, soundMax) = getDynamicRangeWithBaseline(
                        soundData,
                        if (selectedMetric == ChartMetric.SOUND) activeBounds?.first else null,
                        if (selectedMetric == ChartMetric.SOUND) activeBounds?.second else null,
                        30f, 80f, 3.0f
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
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
                                    drawMetricSeries(tempData, tempMin, tempMax, AccentBlue, w, h, fill = false)
                                    drawMetricSeries(vibData, vibMin, vibMax, AccentPurple, w, h, fill = false)
                                    drawMetricSeries(soundData, soundMin, soundMax, AccentAmber, w, h, fill = false)
                                }
                                ChartMetric.TEMP -> {
                                    if (activeBounds != null && !isCalibrating) {
                                        drawNormalRangeBand(activeBounds.first, activeBounds.second, tempMin, tempMax, w, h)
                                    }
                                    drawMetricSeries(tempData, tempMin, tempMax, AccentBlue, w, h, fill = true)
                                }
                                ChartMetric.VIB -> {
                                    if (activeBounds != null && !isCalibrating) {
                                        drawNormalRangeBand(activeBounds.first, activeBounds.second, vibMin, vibMax, w, h)
                                    }
                                    drawMetricSeries(vibData, vibMin, vibMax, AccentPurple, w, h, fill = true)
                                }
                                ChartMetric.SOUND -> {
                                    if (activeBounds != null && !isCalibrating) {
                                        drawNormalRangeBand(activeBounds.first, activeBounds.second, soundMin, soundMax, w, h)
                                    }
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

private fun getDynamicRangeWithBaseline(
    values: List<Float>,
    baseLow: Float?,
    baseHigh: Float?,
    defaultMin: Float,
    defaultMax: Float,
    minPad: Float
): Pair<Float, Float> {
    val all = buildList {
        addAll(values)
        if (baseLow != null) add(baseLow)
        if (baseHigh != null) add(baseHigh)
    }
    if (all.isEmpty()) return defaultMin to defaultMax
    val min = all.minOrNull() ?: defaultMin
    val max = all.maxOrNull() ?: defaultMax
    val diff = max - min

    return if (diff < 0.5f) {
        val pad = kotlin.math.max(minPad, if (max == 0f) 5f else kotlin.math.max(max * 0.08f, 1.5f))
        (min - pad) to (max + pad)
    } else {
        val pad = kotlin.math.max(diff * 0.2f, minPad)
        (min - pad) to (max + pad)
    }
}

private fun DrawScope.drawNormalRangeBand(
    lowVal: Float,
    highVal: Float,
    minVal: Float,
    maxVal: Float,
    width: Float,
    height: Float
) {
    val range = (maxVal - minVal).coerceAtLeast(0.001f)
    val normHigh = ((highVal - minVal) / range).coerceIn(0.04f, 0.96f)
    val normLow = ((lowVal - minVal) / range).coerceIn(0.04f, 0.96f)

    val yHigh = height - (normHigh * height)
    val yLow = height - (normLow * height)
    val topY = kotlin.math.min(yHigh, yLow)
    val bandHeight = kotlin.math.abs(yLow - yHigh).coerceAtLeast(2f)

    // Yeşil yarı saydam normal çalışma bölgesi
    drawRect(
        color = Color(0x2622C55E),
        topLeft = Offset(0f, topY),
        size = Size(width, bandHeight)
    )

    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)

    // Üst Eşik (Anomali Sınırı - Kırmızı Kesikli Çizgi)
    drawLine(
        color = AccentRed.copy(alpha = 0.9f),
        start = Offset(0f, yHigh),
        end = Offset(width, yHigh),
        strokeWidth = 1.6.dp.toPx(),
        pathEffect = dash
    )

    // Alt Sınır (Yeşil Kesikli Çizgi)
    drawLine(
        color = AccentGreen.copy(alpha = 0.8f),
        start = Offset(0f, yLow),
        end = Offset(width, yLow),
        strokeWidth = 1.3.dp.toPx(),
        pathEffect = dash
    )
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

        // Nokta çiz (40 noktada akıcı görünüm için kompakt yarıçap)
        drawCircle(
            color = color,
            radius = 2.0.dp.toPx(),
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

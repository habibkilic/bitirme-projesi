package com.habib.kestirimcibakim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habib.kestirimcibakim.ui.theme.*

@Composable
fun MetricCard(
    modifier: Modifier = Modifier,
    title: String,
    icon: String,
    value: String,
    valueColor: Color,
    zScore: Float?,
    isFrozen: Boolean = false,
    normalRangeText: String? = null,
    isCalibrating: Boolean = false,
    isRangeExceeded: Boolean = false
) {
    Box(
        modifier = modifier
            .background(CardDark, RoundedCornerShape(16.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (isFrozen) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0x33EF4444), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "DONDURULDU",
                                color = AccentRed,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(text = icon, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = value,
                color = valueColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Z-Skoru:",
                    color = TextMuted,
                    fontSize = 12.sp
                )

                val z = zScore ?: 0f
                val (badgeBg, badgeText) = when {
                    z > 3.0f -> Color(0x33EF4444) to AccentRed
                    z > 2.0f -> Color(0x33F59E0B) to AccentAmber
                    else -> Color(0x2622C55E) to AccentGreen
                }

                Box(
                    modifier = Modifier
                        .background(badgeBg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Z: " + String.format("%.2f", z),
                        color = badgeText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Normal Değer Aralığı Şeridi (Kalibrasyon Sonrası)
            if (isCalibrating || normalRangeText != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val (rangeBg, rangeBorder, rangeColor, prefix) = when {
                    isCalibrating -> Quadruple(
                        Color(0x1F38BDF8), Color(0x5938BDF8), AccentBlue, "🔄 Kalibrasyon:"
                    )
                    isRangeExceeded -> Quadruple(
                        Color(0x26EF4444), Color(0x73EF4444), Color(0xFFFCA5A5), "🚨 Eşik Aşıldı!"
                    )
                    else -> Quadruple(
                        Color(0x1A22C55E), Color(0x4D22C55E), Color(0xFF86EFAC), "✅ Normal Aralık:"
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rangeBg, RoundedCornerShape(8.dp))
                        .border(1.dp, rangeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = prefix,
                        color = rangeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isCalibrating) "Öğreniliyor..." else (normalRangeText ?: ""),
                        color = rangeColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

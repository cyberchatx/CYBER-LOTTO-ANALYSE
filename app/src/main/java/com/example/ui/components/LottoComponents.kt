package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.LotteryType
import com.example.domain.model.ModelMetric
import com.example.domain.model.NumberStat
import com.example.ui.theme.AlpineMint
import com.example.ui.theme.AlpineMintContainer
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ErrorCoralContainer
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.EuroBlueBright
import com.example.ui.theme.EuroBlueContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StarGold
import com.example.ui.theme.StarGoldBright
import com.example.ui.theme.StarGoldContainer
import com.example.ui.theme.SurfaceHigh
import com.example.ui.theme.SwissCrimson
import com.example.ui.theme.SwissCrimsonBright
import com.example.ui.theme.SwissCrimsonContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BallStyle {
    EURO_MAIN,
    EURO_STAR,
    SWISS_MAIN,
    SWISS_LUCKY,
    HIT_MATCH,
    MUTED_COLD,
}

fun lotteryAccent(type: LotteryType): Color =
    if (type == LotteryType.EUROMILLIONS) EuroBlue else SwissCrimson

fun lotteryContainer(type: LotteryType): Color =
    if (type == LotteryType.EUROMILLIONS) EuroBlueContainer else SwissCrimsonContainer

fun lotteryBrightAccent(type: LotteryType): Color =
    if (type == LotteryType.EUROMILLIONS) EuroBlueBright else SwissCrimsonBright

@Composable
fun LottoBall(
    number: Int,
    style: BallStyle,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val (bgBrush, borderColor, textColor) = when (style) {
        BallStyle.EURO_MAIN -> Triple(
            Brush.radialGradient(listOf(Color(0xFF28487D), Color(0xFF132441))),
            EuroBlue.copy(alpha = 0.75f),
            TextPrimary,
        )
        BallStyle.EURO_STAR -> Triple(
            Brush.radialGradient(listOf(Color(0xFF5A4311), Color(0xFF2C2008))),
            StarGold.copy(alpha = 0.9f),
            StarGoldBright,
        )
        BallStyle.SWISS_MAIN -> Triple(
            Brush.radialGradient(listOf(Color(0xFF6B2028), Color(0xFF2F0F13))),
            SwissCrimson.copy(alpha = 0.8f),
            TextPrimary,
        )
        BallStyle.SWISS_LUCKY -> Triple(
            Brush.radialGradient(listOf(Color(0xFF13503D), Color(0xFF0A281F))),
            AlpineMint.copy(alpha = 0.9f),
            AlpineMint,
        )
        BallStyle.HIT_MATCH -> Triple(
            Brush.radialGradient(listOf(Color(0xFF10B981), Color(0xFF065F46))),
            AlpineMint,
            Color(0xFF04140E),
        )
        BallStyle.MUTED_COLD -> Triple(
            Brush.radialGradient(listOf(SurfaceHigh, CarbonSurface)),
            BorderSlate,
            TextSecondary,
        )
    }

    val label = if (number < 10) "0$number" else "$number"
    val desc = when (style) {
        BallStyle.EURO_STAR -> "Stern $number"
        BallStyle.SWISS_LUCKY -> "Glückszahl $number"
        else -> "Zahl $number"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgBrush)
            .border(1.2.dp, borderColor, CircleShape)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        if (style == BallStyle.EURO_STAR && size >= 32.dp) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = StarGold.copy(alpha = 0.22f),
                modifier = Modifier.size(size * 0.78f),
            )
        }
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.36f).sp,
            color = textColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun LotterySwitch(
    activeLottery: LotteryType,
    onSelect: (LotteryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CarbonSurface,
        border = BorderStroke(1.dp, BorderSlate),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LotteryType.entries.forEach { type ->
                val selected = activeLottery == type
                val bgColor by animateColorAsState(
                    targetValue = if (selected) lotteryContainer(type) else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "lottery_switch_bg",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (selected) lotteryAccent(type).copy(alpha = 0.7f) else Color.Transparent,
                    label = "lottery_switch_border",
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) lotteryBrightAccent(type) else TextSecondary,
                    label = "lottery_switch_text",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { onSelect(type) }
                        .testTag("switch_${type.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(lotteryAccent(type)),
                        )
                        Text(
                            text = type.shortName,
                            style = MaterialTheme.typography.labelLarge,
                            color = textColor,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeroBannerCard(
    lotteryType: LotteryType,
    verifiedCount: Int,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_analytics_hero_1798451935962)
    } else {
        null
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, BorderSlate),
        color = CarbonSurface,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.15f),
        ) {
            AsyncImage(
                model = R.drawable.img_analytics_hero_1798451935962,
                contentDescription = "Statistische Wahrscheinlichkeitsgrafik",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.94f),
                                ObsidianBg.copy(alpha = 0.72f),
                                Color.Transparent,
                            )
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = lotteryContainer(lotteryType).copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, lotteryAccent(lotteryType).copy(alpha = 0.6f)),
                ) {
                    Text(
                        text = "CYBER LOTTO INTELLIGENCE · V1.0",
                        style = MaterialTheme.typography.labelSmall,
                        color = lotteryBrightAccent(lotteryType),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = lotteryType.displayName,
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${lotteryType.formatLabel} · $verifiedCount / 100 verifiziert",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
    }
}

@Composable
fun TelemetryCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BorderSlate,
    containerColor: Color = CarbonSurface,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun DisclaimerBanner(
    text: String = "Statistischer Vorschlag — keine Gewinnprognose. Vergangene Ziehungen erhöhen nicht die Wahrscheinlichkeit einzelner Zahlen.",
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = WarnAmberContainer.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, WarnAmber.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Transparenzhinweis",
                tint = WarnAmber,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
fun FeedbackBanner(
    message: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (isError) ErrorCoralContainer else AlpineMintContainer
    val accent = if (isError) ErrorCoral else AlpineMint
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_banner_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hinweis schliessen",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun FrequencyDistributionChart(
    stats: List<NumberStat>,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    if (stats.isEmpty()) return
    val maxCount = maxOf(stats.maxOf { it.count }.toFloat(), stats.first().expectedCount.toFloat() * 1.4f, 1f)
    val expected = stats.first().expectedCount.toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
        ) {
            val w = size.width
            val h = size.height - 16f
            val count = stats.size
            val slot = w / count
            val barWidth = (slot * 0.7f).coerceAtLeast(2f)

            stats.forEachIndexed { idx, stat ->
                val ratio = (stat.count / maxCount).coerceIn(0f, 1f)
                val barH = (ratio * h).coerceAtLeast(2f)
                val x = idx * slot + (slot - barWidth) / 2f
                val y = h - barH
                val color = when {
                    stat.zScore >= 1.5 -> accentColor
                    stat.zScore <= -1.5 -> TextMuted.copy(alpha = 0.55f)
                    else -> accentColor.copy(alpha = 0.6f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(3f, 3f),
                )
            }

            // Expected uniform dashed reference line
            val expY = h - (expected / maxCount).coerceIn(0f, 1f) * h
            drawLine(
                color = StarGold,
                start = Offset(0f, expY),
                end = Offset(w, expY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "1",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
            Text(
                text = "— — Erwartungswert Gleichverteilung (${String.format(Locale.GERMAN, "%.1f", expected)}×)",
                style = MaterialTheme.typography.labelSmall,
                color = StarGoldBright,
            )
            Text(
                text = "${stats.size}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
fun BacktestComparisonBarChart(
    metrics: List<ModelMetric>,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    if (metrics.isEmpty()) return
    val maxHit = maxOf(metrics.maxOf { it.avgMainHits }.toFloat(), metrics.first().randomBaselineMain.toFloat() * 1.4f, 0.5f)
    val baseline = metrics.first().randomBaselineMain.toFloat()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        metrics.forEach { m ->
            val ratio = (m.avgMainHits.toFloat() / maxHit).coerceIn(0f, 1f)
            val baseRatio = (baseline / maxHit).coerceIn(0f, 1f)
            val barColor = when {
                m.isStatisticallyBetter -> AlpineMint
                m.kind.name == "RANDOM" -> TextMuted
                m.deltaMainVsRandom > 0.0 -> accentColor
                else -> BorderSlate
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = m.kind.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (m.isStatisticallyBetter) AlpineMint else TextPrimary,
                        fontWeight = if (m.isStatisticallyBetter) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Text(
                        text = String.format(Locale.GERMAN, "Ø %.3f (%+.3f)", m.avgMainHits, m.deltaMainVsRandom),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (m.isStatisticallyBetter) AlpineMint else TextSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(ElevatedCard),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset.Zero,
                            size = Size(size.width * ratio, size.height),
                            cornerRadius = CornerRadius(14f, 14f),
                        )
                        val bx = size.width * baseRatio
                        drawLine(
                            color = StarGold,
                            start = Offset(bx, 0f),
                            end = Offset(bx, size.height),
                            strokeWidth = 3f,
                        )
                    }
                }
            }
        }
        Text(
            text = "| Gelbe Linie = Theoretische Zufallsbasis (${String.format(Locale.GERMAN, "%.3f", baseline)} Haupttreffer)",
            style = MaterialTheme.typography.labelSmall,
            color = StarGoldBright,
        )
    }
}

fun formatTimestamp(millis: Long?): String {
    if (millis == null || millis <= 0L) return "–"
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMAN).format(Date(millis))
}

fun formatDateShort(millis: Long): String {
    return SimpleDateFormat("dd.MM. · HH:mm", Locale.GERMAN).format(Date(millis))
}

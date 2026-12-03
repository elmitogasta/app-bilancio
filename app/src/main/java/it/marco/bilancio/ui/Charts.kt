package it.marco.bilancio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.marco.bilancio.logic.DayBar
import it.marco.bilancio.logic.Neon
import java.util.Locale

/** Barra del budget consumato, con la tacca che indica quanto periodo è trascorso. */
@Composable
fun BudgetBar(spent: Long, budget: Long, elapsedFraction: Float, modifier: Modifier = Modifier) {
    val fraction = if (budget > 0) (spent.toFloat() / budget.toFloat()).coerceIn(0f, 1f) else 0f
    val anim by animateFloatAsState(fraction, animationSpec = tween(900), label = "budgetBar")
    val pctSpent = if (budget > 0) (spent * 100 / budget) else 0L
    val pctTime = (elapsedFraction * 100).toInt()
    val ahead = budget > 0 && spent.toFloat() / budget.toFloat() > elapsedFraction
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                "Budget consumato $pctSpent%",
                style = MaterialTheme.typography.bodySmall,
                color = if (ahead) NeonOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                "periodo trascorso $pctTime%",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(Modifier.fillMaxWidth().height(18.dp).padding(top = 4.dp)) {
            val h = 8.dp.toPx()
            val y = (size.height - h) / 2f
            val radius = CornerRadius(h / 2f, h / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.08f), topLeft = Offset(0f, y), size = Size(size.width, h), cornerRadius = radius)
            if (anim > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(NeonCyan, NeonGreen, NeonOrange, NeonRed),
                        startX = 0f,
                        endX = size.width
                    ),
                    topLeft = Offset(0f, y),
                    size = Size(size.width * anim, h),
                    cornerRadius = radius
                )
            }
            val x = (size.width * elapsedFraction.coerceIn(0f, 1f)).coerceIn(1f, size.width - 1f)
            drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
        }
    }
}

/** Ciambella con la ripartizione delle spese per categoria. */
@Composable
fun DonutChart(slices: List<Pair<Color, Long>>, total: Long, modifier: Modifier = Modifier, diameter: Dp = 112.dp) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(1000)) }
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val arcSize = Size(d, d)
            drawArc(
                color = Color.White.copy(alpha = 0.07f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            if (total > 0) {
                var start = -90f
                val p = progress.value
                for ((color, value) in slices) {
                    if (value <= 0) continue
                    val sweep = 360f * value.toFloat() / total.toFloat() * p
                    drawArc(
                        color = color,
                        startAngle = start,
                        sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Totale", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedMoney(total, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Barre degli ultimi giorni, colorate con il neon di ciascun giorno. */
@Composable
fun WeekBars(days: List<DayBar>, modifier: Modifier = Modifier, onDayClick: ((java.time.LocalDate) -> Unit)? = null) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(900)) }
    val max = (days.maxOfOrNull { it.variable } ?: 0L).coerceAtLeast(1L)
    Column(modifier) {
        val tapModifier = if (onDayClick != null && days.isNotEmpty()) {
            Modifier.pointerInput(days) {
                detectTapGestures { pos ->
                    val idx = (pos.x / size.width * days.size).toInt().coerceIn(0, days.size - 1)
                    onDayClick(days[idx].date)
                }
            }
        } else Modifier
        Canvas(Modifier.fillMaxWidth().height(84.dp).then(tapModifier)) {
            val n = days.size
            if (n == 0) return@Canvas
            val gap = 6.dp.toPx()
            val w = (size.width - gap * (n - 1)) / n
            val minH = 3.dp.toPx()
            days.forEachIndexed { i, d ->
                val h = if (d.variable <= 0L) minH
                else (size.height * d.variable.toFloat() / max.toFloat() * progress.value).coerceAtLeast(minH)
                val color = if (d.neon == Neon.OFF) Color.White.copy(alpha = 0.25f) else neonColor(d.neon)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(i * (w + gap), size.height - h),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            days.forEach { d ->
                Text(
                    d.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.ITALY).uppercase(Locale.ITALY),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

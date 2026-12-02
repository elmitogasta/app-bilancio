package it.marco.bilancio.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Db
import it.marco.bilancio.logic.Fmt
import it.marco.bilancio.logic.Neon
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.roundToLong

val NeonGreen = Color(0xFF39FF14)
val NeonOrange = Color(0xFFFF9F1C)
val NeonRed = Color(0xFFFF1744)
val NeonOff = Color(0xFF546E7A)
val NeonCyan = Color(0xFF00E5FF)

private val Scheme: ColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF00222A),
    secondary = Color(0xFF9FA8DA),
    onSecondary = Color(0xFF111633),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE3E8F0),
    surface = Color(0xFF131C2E),
    onSurface = Color(0xFFE3E8F0),
    surfaceVariant = Color(0xFF1C2740),
    onSurfaceVariant = Color(0xFF9FB3CC),
    surfaceContainer = Color(0xFF16213A),
    surfaceContainerHigh = Color(0xFF1A2642),
    error = Color(0xFFFF6E6E)
)

/** Sfondo sfumato blu notte di tutta l'app. */
val AppBackground: Brush = Brush.verticalGradient(
    listOf(Color(0xFF0B1430), Color(0xFF0B1220), Color(0xFF070B14))
)

/** Bordo luminoso delle schede "vetro". */
val GlassBorder = BorderStroke(1.dp, Color(0x3378C8FF))

@Composable
fun glassColors(): CardColors = CardDefaults.cardColors(
    containerColor = Color.White.copy(alpha = 0.05f),
    contentColor = MaterialTheme.colorScheme.onSurface
)

@Composable
fun BilancioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}

/** Contiene il database e un contatore che fa ricaricare le schermate dopo ogni modifica. */
class AppModel(val db: Db) {
    var version by mutableIntStateOf(0)
        private set

    fun changed() {
        version++
    }
}

fun neonColor(n: Neon): Color = when (n) {
    Neon.GREEN -> NeonGreen
    Neon.ORANGE -> NeonOrange
    Neon.RED -> NeonRed
    Neon.OFF -> NeonOff
}

/** I tre colori del gradiente "tech" per ogni stato. */
private fun neonGradient(n: Neon): List<Color> = when (n) {
    Neon.GREEN -> listOf(Color(0xFF00E5FF), Color(0xFF39FF14), Color(0xFFB2FF59))
    Neon.ORANGE -> listOf(Color(0xFFFFEA00), Color(0xFFFF9F1C), Color(0xFFFF6D00))
    Neon.RED -> listOf(Color(0xFFFF1744), Color(0xFFFF00C8), Color(0xFFFF5252))
    Neon.OFF -> listOf(Color(0xFF37474F), Color(0xFF546E7A), Color(0xFF78909C))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

/**
 * Il neon "vivo": anello a gradiente che ruota, alone che respira,
 * nucleo luminoso e sfarfallio da tubo al neon quando passa ad arancione o rosso.
 */
@Composable
fun NeonLight(neon: Neon, modifier: Modifier = Modifier, size: Dp = 170.dp) {
    val colors = neonGradient(neon)
    val transition = rememberInfiniteTransition(label = "neon")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (neon == Neon.RED) 2600 else 6000, easing = LinearEasing)),
        label = "rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(
                when (neon) {
                    Neon.GREEN -> 2200
                    Neon.ORANGE -> 1100
                    Neon.RED -> 650
                    Neon.OFF -> 3000
                }
            ),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )

    // Sfarfallio quando lo stato peggiora
    val flicker = remember { Animatable(1f) }
    LaunchedEffect(neon) {
        if (neon == Neon.RED || neon == Neon.ORANGE) {
            val seq = listOf(0.15f, 1f, 0.3f, 0.9f, 0.05f, 1f, 0.6f, 1f)
            for (a in seq) {
                flicker.snapTo(a)
                delay(70)
            }
        }
        flicker.snapTo(1f)
    }

    val glowStrength = if (neon == Neon.OFF) 0.3f else pulse
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val a = flicker.value
        // Alone esterno
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors[1].copy(alpha = 0.55f * glowStrength * a),
                    colors[0].copy(alpha = 0.18f * glowStrength * a),
                    Color.Transparent
                ),
                center = center,
                radius = r
            ),
            radius = r
        )
        val ringR = r * 0.58f
        val sweep = Brush.sweepGradient(listOf(colors[0], colors[1], colors[2], colors[0]), center)
        rotate(rotation) {
            // Bagliore largo dell'anello
            drawCircle(brush = sweep, radius = ringR, alpha = 0.3f * glowStrength * a, style = Stroke(width = 18.dp.toPx()))
            // Tubo al neon
            drawCircle(brush = sweep, radius = ringR, alpha = a, style = Stroke(width = 6.dp.toPx()))
        }
        // Nucleo luminoso
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.95f), colors[1], colors[2].copy(alpha = 0.8f)),
                center = center,
                radius = r * 0.42f
            ),
            radius = r * 0.40f,
            alpha = (0.75f + 0.25f * glowStrength) * a
        )
    }
}

/** Importo che "scorre" quando cambia. */
@Composable
fun AnimatedMoney(
    cents: Long,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null
) {
    val value by animateFloatAsState(cents.toFloat(), animationSpec = tween(700), label = "money")
    Text(Fmt.money(value.roundToLong()), style = style, color = color, fontWeight = fontWeight, modifier = modifier)
}

/** Icona della categoria in un cerchio colorato. */
@Composable
fun CategoryIcon(style: CategoryStyle, size: Dp = 36.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(style.color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(style.icon, contentDescription = null, tint = style.color, modifier = Modifier.size(size * 0.55f))
    }
}

fun pickDate(context: Context, initial: LocalDate, onPicked: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, y, m, d -> onPicked(LocalDate.of(y, m + 1, d)) },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth
    ).show()
}

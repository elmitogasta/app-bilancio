package it.marco.bilancio.ui

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Db
import it.marco.bilancio.logic.Neon
import java.time.LocalDate

val NeonGreen = Color(0xFF39FF14)
val NeonOrange = Color(0xFFFF9F1C)
val NeonRed = Color(0xFFFF1744)
val NeonOff = Color(0xFF546E7A)

private val Scheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF4DD0E1),
    onPrimary = Color(0xFF00222A),
    secondary = Color(0xFF9FA8DA),
    onSecondary = Color(0xFF111633),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE3E8F0),
    surface = Color(0xFF131C2E),
    onSurface = Color(0xFFE3E8F0),
    surfaceVariant = Color(0xFF1C2740),
    onSurfaceVariant = Color(0xFFB0BCCD),
    error = Color(0xFFFF6E6E)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

/** La luce al neon: verde, arancione, rossa o spenta, con un bagliore che pulsa. */
@Composable
fun NeonLight(neon: Neon, modifier: Modifier = Modifier) {
    val color = neonColor(neon)
    val transition = rememberInfiniteTransition(label = "neon")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "pulse"
    )
    val glow = if (neon == Neon.OFF) 0.25f else pulse
    Canvas(modifier.size(150.dp)) {
        val r = size.minDimension / 2f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.6f * glow), color.copy(alpha = 0.15f * glow), Color.Transparent),
                center = center,
                radius = r
            ),
            radius = r
        )
        drawCircle(color = color.copy(alpha = 0.9f), radius = r * 0.47f, style = Stroke(width = 5.dp.toPx()))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.95f), color, color.copy(alpha = 0.8f)),
                center = center,
                radius = r * 0.4f
            ),
            radius = r * 0.38f
        )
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

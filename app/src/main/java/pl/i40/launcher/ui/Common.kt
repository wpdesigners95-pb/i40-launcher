package pl.i40.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Kolory z projektu: granat + niebieski podświetlenia przycisków i40. */
object Kolory {
    val Tlo = Color(0xFF040B18)
    val TloSrodek = Color(0xFF081A36)
    val TloJasne = Color(0xFF0F2A52)
    val Karta = Color(0xD1070E1A)
    val Ramka = Color(0x472F8FFF)
    val Ramka2 = Color(0xFF1F2C3A)
    val Akcent = Color(0xFF2F8FFF)
    val Tekst = Color(0xFFE8EDF3)
    val Tekst2 = Color(0xFF9AA7B4)
    val Tekst3 = Color(0xFFC9D2DC)
    val Gps = Color(0xFF38E0A0)
    val GpsBrak = Color(0xFF5A6572)
}

private val KartaShape = RoundedCornerShape(22.dp)

/** Karta: półprzezroczysta, z niebieską poświatą jak podświetlenie przycisków i40. */
fun Modifier.karta(): Modifier = this
    .shadow(
        elevation = 26.dp,
        shape = KartaShape,
        ambientColor = Kolory.Akcent.copy(alpha = 0.45f),
        spotColor = Kolory.Akcent.copy(alpha = 0.45f),
    )
    .clip(KartaShape)
    .background(Kolory.Karta)
    .border(1.dp, Kolory.Ramka, KartaShape)
    .drawBehind {
        // cienka jaśniejsza linia u góry karty (odblask)
        drawLine(
            color = Color(0x3878B4FF),
            start = Offset(22.dp.toPx(), 1.dp.toPx()),
            end = Offset(size.width - 22.dp.toPx(), 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
    }

/** Granatowe tło: jaśniejsze u góry po prawej, w dół prawie czarne. */
fun Modifier.tloGranat(): Modifier = this.drawBehind {
    drawRect(Kolory.Tlo)
    drawRect(
        Brush.radialGradient(
            0f to Kolory.TloJasne,
            0.45f to Kolory.TloSrodek,
            1f to Kolory.Tlo,
            center = Offset(size.width * 0.65f, 0f),
            radius = size.width * 0.9f,
        )
    )
}

/**
 * Projekt jest rysowany w układzie 1280×720 i skalowany do ekranu radia,
 * więc wygląda tak samo niezależnie od gęstości ekranu (DPI) ustawionej w radiu.
 */
@Composable
fun DesignScale(content: @Composable () -> Unit) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(Kolory.Tlo),
        contentAlignment = Alignment.Center,
    ) {
        // Skala według wysokości, a szerokość wypełnia cały ekran – bez pustych pasów po bokach.
        val scale = maxHeight.value / 720f
        val designWidth = maxWidth.value / scale
        val base = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(base.density * scale, 1f)) {
            Box(Modifier.size(designWidth.dp, 720.dp).tloGranat()) { content() }
        }
    }
}

/** Ikona z tej samej ścieżki SVG co w projekcie (siatka 24×24). */
@Composable
fun SvgIcon(
    pathData: String,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Float = 1.8f,
    filled: Boolean = false,
) {
    val path = remember(pathData) { PathParser().parsePathString(pathData).toPath() }
    Canvas(modifier.size(size)) {
        val s = this.size.width / 24f
        scale(s, s, pivot = Offset.Zero) {
            drawPath(
                path = path,
                color = color,
                style = if (filled) Fill else Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

object Ikony {
    const val CHMURA = "M17.5 19H8a5 5 0 1 1 1.2-9.86A6 6 0 0 1 20 11.5a3.75 3.75 0 0 1-2.5 7.5z"
    const val POPRZEDNI = "M6 5h2.5v14H6zM20 5v14L9.5 12z"
    const val NASTEPNY = "M15.5 5H18v14h-2.5zM4 5v14l10.5-7z"
    const val SIATKA = "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z"
    const val PLUS = "M12 5v14M5 12h14"
}

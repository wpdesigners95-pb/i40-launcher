package pl.i40.launcher.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.i40.launcher.R
import pl.i40.launcher.data.AppInfo
import pl.i40.launcher.data.AppRepository
import pl.i40.launcher.data.RadioInfo
import pl.i40.launcher.data.RadioInfoReader
import pl.i40.launcher.data.SpeedState
import pl.i40.launcher.data.Weather
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val PL = Locale.forLanguageTag("pl-PL")
private val FMT_GODZINA = DateTimeFormatter.ofPattern("HH:mm", PL)
private val FMT_DATA = DateTimeFormatter.ofPattern("d MMMM yyyy", PL)   // „18 grudnia 2026”
private val FMT_DZIEN = DateTimeFormatter.ofPattern("EEEE", PL)         // „piątek”

/** Minus jak w projekcie (−2°), a nie krótki łącznik. */
private fun stopnie(t: Int) = (if (t < 0) "−${-t}" else "$t") + "°"

@Composable
fun HomeScreen(
    apps: List<AppInfo>,
    repo: AppRepository,
    speed: SpeedState,
    weather: Weather?,
    onOpenDrawer: () -> Unit,
    onRadioPrev: () -> Unit,
    onRadioNext: () -> Unit,
    onMessage: (String) -> Unit,
    homeRedirectOn: Boolean,
    onEnableHomeRedirect: () -> Unit,
    radioReader: RadioInfoReader,
    fytConnected: Boolean,
    fytInfo: RadioInfo,
    fytDiagnostics: () -> String,
) {
    // Zmiana przypisań w doku podbija wersję, żeby przeliczyć skróty.
    var shortcutsVersion by remember { mutableStateOf(0) }
    var pickFor by remember { mutableStateOf<String?>(null) }

    val dockApps = remember(apps, shortcutsVersion) {
        AppRepository.DOCK_KEYS.map { repo.resolveShortcut(it, apps) }
    }
    val radioApp = remember(apps, shortcutsVersion) { repo.resolveShortcut(AppRepository.KEY_RADIO, apps) }

    // Częstotliwość i nazwa stacji z aplikacji radia (odświeżane co 2 s).
    var radioInfo by remember { mutableStateOf<RadioInfo?>(null) }
    var radioPermitted by remember { mutableStateOf(radioReader.isPermitted()) }
    var radioDiag by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(radioApp?.packageName) {
        while (true) {
            radioPermitted = radioReader.isPermitted()
            radioInfo = radioReader.read(radioApp?.packageName)
            delay(2000)
        }
    }

    fun launchOrPick(key: String, app: AppInfo?) {
        if (app == null || !repo.launch(app.packageName)) {
            pickFor = key
            onMessage("Wybierz aplikację dla tego przycisku")
        }
    }

    Box(Modifier.fillMaxSize()) {
        // ---------- Karty ----------
        Row(
            modifier = Modifier
                .offset(y = 64.dp)
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(500.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            ZegarKarta(weather)
            PredkoscKarta(speed)
            RadioKarta(
                radioApp = radioApp,
                // Najpierw dane z usługi FYT (radio fabryczne), w zapasie powiadomienia / sesje.
                info = if (fytInfo.frequency != null) fytInfo else radioInfo,
                permitted = radioPermitted || fytConnected,
                onPermission = { radioReader.openPermissionSettings() },
                onDiagnostics = { radioDiag = fytDiagnostics() + "\n\n" + radioReader.diagnostics(radioApp?.packageName) },
                onOpen = { launchOrPick(AppRepository.KEY_RADIO, radioApp) },
                onPick = { pickFor = AppRepository.KEY_RADIO },
                onPrev = onRadioPrev,
                onNext = onRadioNext,
            )
        }

        // ---------- Linia podświetlenia nad dokiem ----------
        Box(
            Modifier
                .offset(y = 584.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Kolory.Akcent.copy(alpha = 0.45f), Color.Transparent)
                    )
                )
        )

        // ---------- Podpowiedź: włączenie przekierowania przycisku Home ----------
        // (na karcie zegara, pod datą – rysowana na wierzchu, żeby dało się ją kliknąć)
        if (!homeRedirectOn) {
            Box(
                modifier = Modifier
                    .offset(x = 32.dp, y = 470.dp)
                    .width(288.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .background(Kolory.Akcent.copy(alpha = 0.18f))
                    .border(1.dp, Kolory.Akcent.copy(alpha = 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                    .clickable(onClick = onEnableHomeRedirect)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Dotknij, aby przycisk Home otwierał ten launcher",
                    color = Kolory.Tekst, fontSize = 16.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                )
            }
        }

        // ---------- Dok ----------
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(128.dp)
                .padding(horizontal = 4.dp),
        ) {
            for (cell in 0 until 7) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (cell == 3) {
                        AplikacjeTrojkat(onOpenDrawer)
                    } else {
                        val slot = if (cell < 3) cell else cell - 1
                        val key = AppRepository.DOCK_KEYS[slot]
                        val app = dockApps[slot]
                        DokPrzycisk(
                            app = app,
                            fallbackLabel = AppRepository.DOCK_DEFAULT_LABELS[slot],
                            onClick = { launchOrPick(key, app) },
                            onLongClick = { pickFor = key },
                        )
                    }
                }
            }
        }
    }

    radioDiag?.let { text ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { radioDiag = null },
            confirmButton = {
                Text(
                    "Zamknij", color = Kolory.Akcent, fontSize = 18.sp,
                    modifier = Modifier.clickable { radioDiag = null }.padding(12.dp),
                )
            },
            title = { Text("Co widzi launcher z radia", fontSize = 22.sp) },
            text = {
                Text(
                    text, fontSize = 15.sp,
                    modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                )
            },
        )
    }

    pickFor?.let { key ->
        AppPickerDialog(
            apps = apps,
            title = if (key == AppRepository.KEY_RADIO) "Aplikacja radia FM" else "Wybierz aplikację do przycisku",
            onPick = { app ->
                repo.setShortcut(key, app.packageName)
                shortcutsVersion++
                pickFor = null
            },
            onDismiss = { pickFor = null },
        )
    }
}

// ======================= Zegar + pogoda =======================

@Composable
private fun RowScope.ZegarKarta(weather: Weather?) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }
    Column(
        modifier = Modifier
            .width(320.dp)
            .fillMaxHeight()
            .karta()
            .padding(horizontal = 28.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(now.format(FMT_GODZINA), color = Kolory.Tekst, fontSize = 92.sp, lineHeight = 92.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(12.dp))
        Text(now.format(FMT_DATA), color = Kolory.Tekst2, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(now.format(FMT_DZIEN), color = Kolory.Akcent, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(40.dp))
        Box(
            Modifier
                .fillMaxWidth(0.85f)
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Kolory.Akcent.copy(alpha = 0.4f), Color.Transparent)
                    )
                )
        )
        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SvgIcon(Ikony.CHMURA, 46.dp, Kolory.Akcent, strokeWidth = 1.5f)
            Spacer(Modifier.width(14.dp))
            Text(weather?.let { stopnie(it.temp) } ?: "--°", color = Kolory.Tekst, fontSize = 44.sp, lineHeight = 44.sp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(weather?.description ?: "Brak danych", color = Kolory.Tekst2, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    weather?.let { "odczuwalna ${stopnie(it.feelsLike)}" } ?: "pogody",
                    color = Kolory.Tekst2, fontSize = 15.sp, maxLines = 1,
                )
            }
        }
    }
}

// ======================= Prędkość =======================

@Composable
private fun RowScope.PredkoscKarta(speed: SpeedState) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .karta(),
    ) {
        // Droga
        Canvas(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(300.dp)
        ) {
            val fx = size.width / 480f
            val fy = size.height / 190f
            fun p(x: Float, y: Float) = Offset(x * fx, y * fy)
            val road = Path().apply {
                moveTo(150 * fx, 0f); lineTo(330 * fx, 0f); lineTo(470 * fx, 190 * fy); lineTo(10 * fx, 190 * fy); close()
            }
            drawPath(road, Brush.verticalGradient(listOf(Color(0x00111820), Color(0xF2070A0E))))
            val edges = listOf(p(150f, 0f) to p(10f, 190f), p(330f, 0f) to p(470f, 190f))
            for ((a, b) in edges) {
                drawLine(Kolory.Akcent.copy(alpha = 0.18f), a, b, strokeWidth = 12.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Kolory.Akcent.copy(alpha = 0.55f), a, b, strokeWidth = 4.dp.toPx())
                drawLine(Color(0xFFBCDCFF), a, b, strokeWidth = 1.5.dp.toPx())
            }
            for ((y1, y2) in listOf(8f to 26f, 44f to 70f, 92f to 128f, 154f to 190f)) {
                drawLine(Color(0xB3E6F0FF), p(240f, y1), p(240f, y2), strokeWidth = 3.dp.toPx())
            }
        }

        // Cień pod autem i czerwony odblask świateł na jezdni
        Canvas(
            Modifier
                .align(Alignment.BottomCenter)
                .offset(y = (-38).dp)
                .size(240.dp, 32.dp)
        ) {
            val w = size.width
            val h = size.height
            drawOval(
                Brush.radialGradient(listOf(Color(0xB3000000), Color.Transparent), center = Offset(w / 2, h * 0.6f), radius = w / 2),
                topLeft = Offset(w * 0.07f, h * 0.2f), size = Size(w * 0.86f, h * 0.75f),
            )
            for (cx in listOf(w * 0.22f, w * 0.78f)) {
                drawOval(
                    Brush.radialGradient(listOf(Color(0x66FF2340), Color.Transparent), center = Offset(cx, h * 0.8f), radius = w * 0.14f),
                    topLeft = Offset(cx - w * 0.14f, h * 0.55f), size = Size(w * 0.28f, h * 0.45f),
                )
            }
        }

        // Auto (Twoje zdjęcie i40)
        Image(
            painter = painterResource(R.drawable.auto_tyl),
            contentDescription = "Hyundai i40",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 50.dp)
                .size(190.dp, 152.dp),
        )

        // Kropka GPS
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 30.dp, end = 28.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(if (speed.hasFix) Kolory.Gps else Kolory.GpsBrak)
        )

        // Prędkość
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = if (speed.hasFix && speed.kmh != null) "${speed.kmh}" else "--",
                color = Kolory.Tekst, fontSize = 112.sp, lineHeight = 112.sp,
            )
            Spacer(Modifier.width(10.dp))
            Text("km/h", color = Kolory.Tekst2, fontSize = 24.sp, modifier = Modifier.padding(bottom = 18.dp))
        }
    }
}

// ======================= Radio =======================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RadioKarta(
    radioApp: AppInfo?,
    info: RadioInfo?,
    permitted: Boolean,
    onPermission: () -> Unit,
    onDiagnostics: () -> Unit,
    onOpen: () -> Unit,
    onPick: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val phase by rememberInfiniteTransition(label = "fale").animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "faza",
    )
    val barColors = listOf(Color(0xFF2F8FFF), Color(0xFF4DA3FF), Color(0xFF1E6FE0), Color(0xFF5EC8FF))

    Column(
        modifier = Modifier
            .width(336.dp)
            .fillMaxHeight()
            .karta()
            .combinedClickable(onClick = onOpen, onLongClick = onPick)
            .padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 20.dp),
    ) {
        // Nagłówek i fale razem, wyśrodkowane w pionie – bez pustej przestrzeni pod „FM”.
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                // Dotknięcie „FM” pokazuje, co launcher widzi z aplikacji radia (diagnostyka).
                Text(
                    "FM", color = Kolory.Tekst, fontSize = 40.sp, lineHeight = 40.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(onClick = onDiagnostics),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = info?.frequency ?: "--.--",
                    color = Kolory.Tekst, fontSize = 52.sp, lineHeight = 52.sp,
                )
                Spacer(Modifier.width(6.dp))
                Text("MHz", color = Kolory.Tekst2, fontSize = 18.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            if (permitted) {
                if (info?.station != null) Text(
                    text = info.station,
                    color = Kolory.Akcent, fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    text = "Dotknij, aby pokazywać stację",
                    color = Kolory.Akcent, fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .clickable(onClick = onPermission)
                        .padding(vertical = 6.dp),
                )
            }

            Spacer(Modifier.height(24.dp))
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val n = 28
                val bw = 4.dp.toPx()
                val gap = 5.dp.toPx()
                val total = n * bw + (n - 1) * gap
                var x = (size.width - total) / 2
                for (i in 0 until n) {
                    val h = (24 + 80 * abs(sin(i * 0.9f + phase) * cos(i * 0.37f))).dp.toPx()
                    drawRoundRect(
                        color = barColors[i % barColors.size].copy(alpha = 0.85f),
                        topLeft = Offset(x, (size.height - h) / 2),
                        size = Size(bw, h),
                        cornerRadius = CornerRadius(bw / 2),
                    )
                    x += bw + gap
                }
            }

        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(60.dp, 52.dp).clickable(onClick = onPrev),
                contentAlignment = Alignment.Center,
            ) { SvgIcon(Ikony.POPRZEDNI, 30.dp, Kolory.Tekst, filled = true) }
            Text(
                text = radioApp?.label ?: "Przytrzymaj, aby wybrać",
                color = Kolory.Tekst2, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(60.dp, 52.dp).clickable(onClick = onNext),
                contentAlignment = Alignment.Center,
            ) { SvgIcon(Ikony.NASTEPNY, 30.dp, Kolory.Tekst, filled = true) }
        }
    }
}

// ======================= Dok =======================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DokPrzycisk(
    app: AppInfo?,
    fallbackLabel: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .clip(CircleShape)
                .border(2.dp, Kolory.Ramka2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (app != null) {
                Image(app.icon, contentDescription = null, modifier = Modifier.size(34.dp))
            } else {
                SvgIcon(Ikony.PLUS, 26.dp, Kolory.Akcent, strokeWidth = 2f)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = app?.label ?: fallbackLabel,
            color = Kolory.Tekst3, fontSize = 15.sp, lineHeight = 18.sp,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

private val TrojkatShape = GenericShape { size, _ ->
    moveTo(size.width / 2f, 0f)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
private fun AplikacjeTrojkat(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(TrojkatShape)
            .background(
                Brush.verticalGradient(
                    listOf(Kolory.Akcent.copy(alpha = 0.22f), Kolory.Akcent.copy(alpha = 0.03f))
                )
            )
            .clickable(onClick = onClick)
            .padding(top = 34.dp),
        contentAlignment = Alignment.Center,
    ) {
        SvgIcon(Ikony.SIATKA, 30.dp, Kolory.Tekst)
    }
}

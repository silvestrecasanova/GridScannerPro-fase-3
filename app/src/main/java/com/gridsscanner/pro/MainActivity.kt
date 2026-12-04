package com.gridsscanner.pro

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private val bg = Color(0xFF0B1220)
private val panel = Color(0xFF172235)
private val green = Color(0xFF22C55E)

class MainActivity : ComponentActivity() {
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        App.instance = applicationContext
        Alerts.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        val req = PeriodicWorkRequestBuilder<ScanWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("grid-scanner-background", ExistingPeriodicWorkPolicy.UPDATE, req)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = green, background = bg, surface = panel)) { ScannerScreen() } }
    }
}

private fun statusOf(r: MarketResult): Status? = Status.values().firstOrNull { it.label == r.status }
private fun p1(x: Double): String = String.format(java.util.Locale.US, "%.1f", x)
private fun p2(x: Double): String = String.format(java.util.Locale.US, "%.2f", x)
private fun fmtPrice(v: Double): String = String.format(java.util.Locale.US, if (v >= 100) "%.2f" else if (v >= 1) "%.4f" else "%.6f", v)
private fun numText(x: Double): String = if (x == Math.floor(x)) x.toLong().toString() else x.toString()

@Composable
fun ScannerScreen() {
    var rows by remember { mutableStateOf<List<MarketResult>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Listo para analizar Binance Spot") }
    var last by remember { mutableStateOf("") }
    var watchSymbol by remember { mutableStateOf("") }
    var watchLower by remember { mutableStateOf("") }
    var watchUpper by remember { mutableStateOf("") }
    var watchMessage by remember { mutableStateOf("Sin rango vigilado") }
    var selected by remember { mutableStateOf<MarketResult?>(null) }
    val initial = remember { GridSettingsStore.load(App.instance) }
    var capitalText by remember { mutableStateOf(numText(initial.capital)) }
    var targetText by remember { mutableStateOf(numText(initial.targetPct)) }
    var feeText by remember { mutableStateOf(numText(initial.feePct)) }
    var onTotal by remember { mutableStateOf(initial.targetOnTotal) }
    val capital = capitalText.replace(',', '.').toDoubleOrNull()
    val target = targetText.replace(',', '.').toDoubleOrNull()
    val fee = feeText.replace(',', '.').toDoubleOrNull()
    val inputsOk = capital != null && capital > 0 && target != null && target > 0 && fee != null && fee >= 0
    val settings = GridSettings(capital ?: 1000.0, target ?: 0.5, onTotal, fee ?: 0.10)
    LaunchedEffect(capitalText, targetText, feeText, onTotal) { if (inputsOk) GridSettingsStore.save(App.instance, settings) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        GridWatch.read(App.instance)?.let { (s, lo, hi) ->
            watchSymbol = s; watchLower = lo.toString(); watchUpper = hi.toString(); watchMessage = "Vigilando $s · $lo a $hi"
        }
    }
    suspend fun runScan() {
        if (busy) return
        busy = true; message = "Conectando con Binance..."
        try {
            val breakoutStates = BreakoutStore.load(App.instance)
            rows = MarketScanner.scan({ message = it }, breakoutStates)
            BreakoutStore.save(App.instance, breakoutStates)
            last = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
            message = "Análisis completado: ${rows.size} mercados evaluados"
            rows.filter { it.status == "PELIGRO DE RUPTURA" || it.status == "NO ACTIVAR / SALIR" }.take(4).forEachIndexed { i, r ->
                Alerts.notify(App.instance, "${r.symbol}: ${r.status}", r.detail, 300 + i)
            }
        } catch (e: Exception) { message = "Error: ${e.message ?: "No se pudo consultar Binance"}" }
        busy = false
    }
    LaunchedEffect(Unit) {
        while (true) { delay(300_000); if (!busy) runScan() }
    }
    // Plan de grid de cada mercado con LA CONFIGURACIÓN DEL USUARIO (se recalcula al cambiar capital, % o comisión)
    val plans = remember(rows, settings) {
        rows.associate { r ->
            r.symbol to GridPlanner.plan(r.price, r.support, r.resistance, r.tolerance, r.validRange, r.touches, r.pathPctPerDay, r.minNotional, statusOf(r), settings)
        }
    }
    // Recomendados = estado ÓPTIMO/BUENO y objetivo alcanzable con tu capital y comisión (no se fuerzan 4 si no los hay)
    val recommended = remember(rows, plans) {
        rows.filter { r ->
            val st = statusOf(r)
            (st == Status.OPTIMAL || st == Status.GOOD) && plans[r.symbol]?.feasible == true
        }.sortedByDescending { it.score }.take(4)
    }
    val others = rows.filter { r -> recommended.none { it.symbol == r.symbol } }

    LazyColumn(Modifier.fillMaxSize().background(bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column { Text("GRID SCANNER PRO", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold); Text("BINANCE SPOT · USDT", color = Color.LightGray, fontSize = 12.sp) }
                    Text("● LIVE", color = green, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("UNIVERSO", "100 pares", Modifier.weight(1f))
                    StatBox("RECOMENDADOS", "${recommended.size}", Modifier.weight(1f))
                    StatBox("ÚLTIMO", if (last.isBlank()) "--:--" else last, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Text("MI GRID", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = capitalText, onValueChange = { capitalText = it }, label = { Text("Capital USDT") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = targetText, onValueChange = { targetText = it }, label = { Text("Ganancia neta %") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = feeText, onValueChange = { feeText = it }, label = { Text("Comisión %") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { onTotal = !onTotal }) { Text(if (onTotal) "% SOBRE CAPITAL TOTAL" else "% POR CELDA DE GRID", fontSize = 11.sp) }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (!inputsOk) "Revisa los números (deben ser positivos)."
                        else if (onTotal) "Ganancia neta de cada ciclo, medida sobre TODO tu capital (pocos grids)."
                        else "Ganancia neta de cada ciclo (compra+venta) sobre lo invertido en esa celda, ya descontadas comisiones.",
                        color = if (inputsOk) Color(0xFFCBD5E1) else Color(0xFFF97316), fontSize = 10.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = { scope.launch { runScan() } }, enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = green, contentColor = Color.Black)) {
                    Text(if (busy) "ANALIZANDO..." else "ACTUALIZAR AHORA", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Text("VIGILANCIA DE TU GRID", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = watchSymbol, onValueChange = { watchSymbol = it.uppercase() }, label = { Text("Par") }, singleLine = true, modifier = Modifier.weight(1.0f))
                    OutlinedTextField(value = watchLower, onValueChange = { watchLower = it }, label = { Text("Límite inferior") }, singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = watchUpper, onValueChange = { watchUpper = it }, label = { Text("Superior") }, singleLine = true, modifier = Modifier.weight(1.2f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = {
                        val lo = watchLower.toDoubleOrNull(); val hi = watchUpper.toDoubleOrNull()
                        if (watchSymbol.endsWith("USDT") && lo != null && hi != null && lo > 0 && hi > lo) {
                            GridWatch.save(App.instance, watchSymbol, lo, hi); watchMessage = "Vigilando ${watchSymbol.trim()} · $lo a $hi"
                        } else watchMessage = "Verifica el par USDT y los límites (superior mayor que inferior)."
                    }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))) { Text("GUARDAR RANGO") }
                    Spacer(Modifier.width(8.dp)); Text(watchMessage, color = Color(0xFFCBD5E1), fontSize = 10.sp)
                }
                Spacer(Modifier.height(8.dp))
                Text(message, color = Color(0xFFCBD5E1), fontSize = 12.sp)
            }
        }
        item { Text("MEJORES MERCADOS PARA TU GRID", color = Color.White, fontWeight = FontWeight.Bold) }
        if (rows.isEmpty()) {
            item { Text("Pulsa ACTUALIZAR AHORA para escanear los 100 pares USDT de mayor volumen.", color = Color.LightGray) }
        } else {
            if (recommended.isEmpty()) {
                item { Text("Hoy ningún mercado cumple a la vez: estado bueno/óptimo y objetivo alcanzable con tu capital y comisión. Revisa el resto del ranking o ajusta tu objetivo.", color = Color(0xFFFBBF24), fontSize = 12.sp) }
            } else if (recommended.size < 4) {
                item { Text("Solo ${recommended.size} mercado(s) cumplen hoy. No se rellenan con mercados que no sirven.", color = Color(0xFFFBBF24), fontSize = 12.sp) }
            }
            items(recommended) { r -> MarketCard(r, plans[r.symbol]) { selected = r } }
            item { Text("RESTO DEL RANKING (no recomendados ahora)", color = Color.White, fontWeight = FontWeight.Bold) }
            items(others) { r -> MarketCard(r, plans[r.symbol]) { selected = r } }
        }
        item { Text("Solo análisis. No ejecuta órdenes. Binance API pública. Las estimaciones no garantizan ganancias.", color = Color(0xFF94A3B8), fontSize = 10.sp) }
    }

    val sel = selected
    if (sel != null) {
        val plan = plans[sel.symbol]
        if (plan != null) {
            GridPlanDialog(sel, plan, settings,
                onUse = {
                    watchSymbol = sel.symbol; watchLower = fmtPrice(plan.lower); watchUpper = fmtPrice(plan.upper)
                    watchMessage = "Rango cargado: pulsa GUARDAR RANGO para vigilarlo"; selected = null
                },
                onClose = { selected = null })
        }
    }
}

@Composable private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(panel, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Text(label, color = Color.LightGray, fontSize = 10.sp); Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable private fun MarketCard(r: MarketResult, plan: GridPlan?, onClick: () -> Unit) {
    val color = when {
        r.status == "ÓPTIMO PARA ACTIVAR" -> Color(0xFF22C55E)
        r.status == "BUENO PARA ACTIVAR" -> Color(0xFF86EFAC)
        r.status == "REGULAR" -> Color(0xFFFACC15)
        r.status == "PELIGRO DE RUPTURA" -> Color(0xFFF97316)
        else -> Color(0xFFEF4444)
    }
    Column(Modifier.fillMaxWidth().background(panel, RoundedCornerShape(13.dp)).clickable(onClick = onClick).padding(13.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(r.symbol, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("${r.score}/100", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Text(r.status, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(5.dp))
        Text(r.detail, color = Color(0xFFCBD5E1), fontSize = 11.sp)
        Spacer(Modifier.height(5.dp))
        if (plan != null) {
            if (plan.feasible) {
                Text("▶ Grid sugerido: ${plan.grids} grids · ${fmtPrice(plan.lower)} – ${fmtPrice(plan.upper)} · neto ${p2(plan.netPct)}% por ciclo (toca para ver el plan)", color = Color(0xFF86EFAC), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            } else {
                Text("Con tu capital y objetivo no es viable aquí (toca para ver por qué)", color = Color(0xFFF97316), fontSize = 11.sp)
            }
            Spacer(Modifier.height(5.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Vol. 24h: ${compact(r.volumeUsdt)} USDT", color = Color.LightGray, fontSize = 10.sp)
            Text("Riesgo ruptura: ${r.breakoutRisk}%", color = if (r.breakoutRisk >= 52) Color(0xFFF97316) else Color.LightGray, fontSize = 10.sp)
        }
    }
}

@Composable private fun PlanLine(label: String, value: String) {
    Column {
        Text(label, color = Color(0xFF94A3B8), fontSize = 11.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable private fun GridPlanDialog(r: MarketResult, plan: GridPlan, s: GridSettings, onUse: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onUse) { Text("USAR EN VIGILANCIA") } },
        dismissButton = { TextButton(onClick = onClose) { Text("CERRAR") } },
        title = { Text("Plan de grid · ${r.symbol}", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Capital ${p2(s.capital)} USDT · objetivo ${p2(s.targetPct)}% neto " + (if (s.targetOnTotal) "sobre el capital total" else "por celda") + " · comisión ${p2(s.feePct)}% por operación",
                    color = Color(0xFFCBD5E1), fontSize = 11.sp
                )
                if (!plan.feasible) Text("⚠ NO VIABLE con tu configuración actual", color = Color(0xFFF97316), fontWeight = FontWeight.Bold)
                PlanLine("Rango recomendado del grid", "Mínimo ${fmtPrice(plan.lower)}  ·  Máximo ${fmtPrice(plan.upper)}")
                if (plan.grids > 0) {
                    PlanLine("Número de grids", "${plan.grids}  (cada escalón sube ≈ ${p2(plan.stepPct)}%)")
                    PlanLine("Capital por orden", "${p2(plan.orderUsdt)} USDT")
                    PlanLine(
                        "Ganancia por ciclo (compra + venta)",
                        "${p2(plan.stepPct)}% bruto − ${p2(plan.feesPct)}% comisiones − ${p2(plan.marginPct)}% margen = ${p2(plan.netPct)}% neto ≈ ${p2(plan.profitPerCycleUsdt)} USDT (${p2(plan.profitPerCycleOfTotalPct)}% del capital total)"
                    )
                    PlanLine(
                        "Estimación diaria (referencial)",
                        "≈ ${p1(plan.cyclesPerDay)} ciclos/día → ≈ ${p2(plan.dailyProfitUsdt)} USDT/día, según lo que se movió el precio en los últimos 7 días. No está garantizado."
                    )
                }
                plan.warnings.forEach { w -> Text("• $w", color = Color(0xFFFBBF24), fontSize = 12.sp) }
                Text(
                    "Es una estimación con datos pasados; la app no ejecuta órdenes. Crea el grid en Binance (Spot Grid, modo geométrico) con estos valores y vigílalo aquí.",
                    color = Color(0xFF94A3B8), fontSize = 10.sp
                )
            }
        }
    )
}
private fun compact(v: Double): String = when { v >= 1e9 -> "%.2fB".format(v/1e9); v >= 1e6 -> "%.1fM".format(v/1e6); else -> "%.0fK".format(v/1e3) }

object App { lateinit var instance: android.content.Context }

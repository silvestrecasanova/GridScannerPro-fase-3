package com.gridsscanner.pro

import android.content.Context
import kotlin.math.expm1
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Lo que el usuario configura para SU grid.
 * targetPct = ganancia NETA (después de comisiones de compra y venta) que quiere por cada ciclo de grid, en %.
 * targetOnTotal = false: el % es sobre lo invertido en esa celda (lo habitual: "profit per grid").
 *                 true : el % es sobre el CAPITAL TOTAL por ciclo (da muchos menos grids).
 * feePct = comisión de Binance por operación, en % (0.10 = 0.10%; con descuento BNB suele ser 0.075).
 */
data class GridSettings(
    val capital: Double = 1000.0,
    val targetPct: Double = 0.5,
    val targetOnTotal: Boolean = false,
    val feePct: Double = 0.10
)

data class GridPlan(
    val feasible: Boolean, val lower: Double, val upper: Double, val grids: Int, val stepPct: Double,
    val feesPct: Double, val marginPct: Double, val netPct: Double, val orderUsdt: Double,
    val profitPerCycleUsdt: Double, val profitPerCycleOfTotalPct: Double, val cyclesPerDay: Double, val dailyProfitUsdt: Double,
    val warnings: List<String>
)

/**
 * Recomienda rango y número de grids (idéntico a reference/grid_ref.py).
 * Grid geométrico: cada escalón sube un % constante s = (superior/inferior)^(1/N) - 1.
 * Un ciclo = comprar en un nivel y vender en el siguiente: neto = s - 2*comisión - margen.
 * N = el MAYOR número de grids que cumple el objetivo, limitado por el capital (cada orden >= mínimo del par * 1.1).
 * Todo es una ESTIMACIÓN: no garantiza ganancias.
 */
object GridPlanner {
    const val MARGIN_PCT = 0.05      // colchón por ciclo para deslizamiento, llenados parciales y redondeos
    const val MAX_GRIDS = 100
    const val NOTIONAL_BUFFER = 1.1

    private fun r1(x: Double): String = (Math.round(x * 10.0) / 10.0).toString()
    private fun r2(x: Double): String = (Math.round(x * 100.0) / 100.0).toString()

    fun plan(
        price: Double, support: Double, resistance: Double, tolerance: Double, validRange: Boolean, touches: Int,
        pathPctPerDay: Double, minNotional: Double, status: Status?, s: GridSettings
    ): GridPlan {
        val w = ArrayList<String>()
        val lower = max(support - tolerance, support * 0.5)
        val upper = resistance + tolerance
        val fees = 2.0 * s.feePct
        if (!(upper > lower && lower > 0.0)) {
            return GridPlan(false, lower, upper, 0, 0.0, fees, MARGIN_PCT, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, listOf("No hay un rango válido para calcular el grid."))
        }
        if (!validRange) w.add("El escáner no encontró un rango fiable (soportes y resistencias poco definidos).")
        else if (touches < 2) w.add("El rango tiene pocos toques en sus límites ($touches): es débil.")
        if (status != null && status != Status.OPTIMAL && status != Status.GOOD) w.add("El escáner NO recomienda activar grid en este mercado ahora (estado: ${status.label}).")
        if (price < lower || price > upper) {
            w.add("El precio actual está FUERA del rango recomendado: el grid no arrancaría equilibrado.")
        } else {
            val pos = (price - lower) / (upper - lower)
            if (pos <= 0.1 || pos >= 0.9) w.add("El precio está muy cerca de un borde del rango.")
        }
        val logW = ln(upper / lower)
        val nCap = floor(s.capital / (minNotional * NOTIONAL_BUFFER)).toInt()
        val nMax = min(MAX_GRIDS, nCap)
        if (nMax < 1) {
            w.add("Capital insuficiente: cada orden debe ser de al menos ${r2(minNotional * NOTIONAL_BUFFER)} USDT (mínimo del par con 10% de colchón).")
            return GridPlan(false, lower, upper, 0, 0.0, fees, MARGIN_PCT, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, w)
        }
        var grids = 0
        for (n in nMax downTo 1) {
            val step = expm1(logW / n) * 100.0
            val net = step - fees - MARGIN_PCT
            val need = if (s.targetOnTotal) s.targetPct * n else s.targetPct
            if (net >= need) {
                grids = n
                break
            }
        }
        val feasible = grids > 0
        if (!feasible) {
            grids = 1
            val net1 = expm1(logW) * 100.0 - fees - MARGIN_PCT
            if (net1 <= 0.0) w.add("Este rango no cubre las comisiones: ni con un solo escalón habría ganancia neta.")
            else w.add("No se puede alcanzar el objetivo en este rango. Lo máximo posible es ${r2(net1)}% neto por ciclo.")
        }
        val stepPct = expm1(logW / grids) * 100.0
        val net = stepPct - fees - MARGIN_PCT
        val order = s.capital / grids
        val profit = order * net / 100.0
        val cycles = if (!pathPctPerDay.isNaN() && pathPctPerDay > 0.0 && stepPct > 0.0) pathPctPerDay / stepPct / 2.0 else 0.0
        val daily = if (net > 0.0) cycles * profit else 0.0
        if (feasible && cycles < 1.0) w.add("Se estiman pocos ciclos por día (${r1(cycles)}): el mercado se mueve poco para este paso.")
        if (feasible && s.targetOnTotal && grids <= 3) w.add("Con el objetivo medido sobre el capital total quedan pocos grids ($grids); con el objetivo por celda habría más.")
        return GridPlan(feasible, lower, upper, grids, stepPct, fees, MARGIN_PCT, net, order, profit, net / grids, cycles, daily, w)
    }
}

/** Guarda la configuración del usuario en el teléfono. */
object GridSettingsStore {
    private const val PREFS = "grid_scanner_settings"

    fun load(ctx: Context): GridSettings {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val d = GridSettings()
        return GridSettings(
            capital = p.getString("capital", null)?.toDoubleOrNull() ?: d.capital,
            targetPct = p.getString("targetPct", null)?.toDoubleOrNull() ?: d.targetPct,
            targetOnTotal = p.getBoolean("targetOnTotal", d.targetOnTotal),
            feePct = p.getString("feePct", null)?.toDoubleOrNull() ?: d.feePct
        )
    }

    fun save(ctx: Context, s: GridSettings) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("capital", s.capital.toString())
            .putString("targetPct", s.targetPct.toString())
            .putBoolean("targetOnTotal", s.targetOnTotal)
            .putString("feePct", s.feePct.toString())
            .apply()
    }
}

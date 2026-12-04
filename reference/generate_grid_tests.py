"""Genera app/src/test/.../GridPlannerGoldenTest.kt con casos calculados por grid_ref.py (no editar a mano el .kt)."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
import grid_ref as G

BASE = dict(price=100.0, support=98.0, resistance=102.0, tolerance=0.5, valid_range=True, touches=3, path_pct_day=20.0, min_notional=5.0, status="OPTIMAL",
            capital=1000.0, target_pct=0.5, target_on_total=False, fee_pct=0.10)
VARIANTES = [dict(), dict(target_on_total=True), dict(capital=20.0), dict(capital=4.0), dict(support=99.95, resistance=100.05, tolerance=0.02),
             dict(fee_pct=0.075), dict(fee_pct=0.2), dict(target_pct=1.0), dict(status="EXIT"), dict(status=None), dict(price=120.0), dict(price=97.8),
             dict(valid_range=False, touches=0), dict(touches=1), dict(path_pct_day=0.5), dict(capital=5000.0, target_pct=0.3),
             dict(support=62100.0, resistance=66500.0, tolerance=210.0, price=64300.0, path_pct_day=3.4, min_notional=5.0, capital=1000.0),
             dict(support=0.0452, resistance=0.0488, tolerance=0.0004, price=0.0468, path_pct_day=9.5, min_notional=1.0, capital=300.0, target_pct=0.6, fee_pct=0.075),
             dict(support=1.50, resistance=1.58, tolerance=0.01, price=1.55, path_pct_day=6.0, capital=500.0, target_on_total=True, target_pct=0.4),
             dict(support=99.0, resistance=101.0, tolerance=0.3, target_pct=3.0)]
f = lambda x: repr(float(x))
casos = []
for v in VARIANTES:
    d = dict(BASE); d.update(v); r = G.plan(**d); st = "null" if d["status"] is None else '"%s"' % d["status"]
    casos.append(f'        Case({f(d["price"])}, {f(d["support"])}, {f(d["resistance"])}, {f(d["tolerance"])}, {str(d["valid_range"]).lower()}, {d["touches"]}, {f(d["path_pct_day"])}, {f(d["min_notional"])}, {st}, '
                 f'{f(d["capital"])}, {f(d["target_pct"])}, {str(d["target_on_total"]).lower()}, {f(d["fee_pct"])}, '
                 f'{str(r["feasible"]).lower()}, {r["grids"]}, {f(r["lower"])}, {f(r["upper"])}, {f(r["stepPct"])}, {f(r["netPct"])}, {f(r["orderUsdt"])}, {f(r["profitPerCycleUsdt"])}, {f(r["cyclesPerDay"])}, {f(r["dailyProfitUsdt"])}, {len(r["warnings"])})')
kt = '''package com.gridsscanner.pro

import org.junit.Assert.assertEquals
import org.junit.Test

/** ARCHIVO GENERADO por reference/generate_grid_tests.py (no editar a mano): compara GridPlanner con la referencia Python en %d casos. */
class GridPlannerGoldenTest {
    private data class Case(
        val price: Double, val support: Double, val resistance: Double, val tol: Double, val valid: Boolean, val touches: Int, val path: Double,
        val minNotional: Double, val status: String?, val capital: Double, val target: Double, val onTotal: Boolean, val fee: Double,
        val feasible: Boolean, val grids: Int, val lower: Double, val upper: Double, val step: Double, val net: Double, val order: Double,
        val profit: Double, val cycles: Double, val daily: Double, val warnings: Int
    )

    private val CASES = listOf(
%s
    )

    private fun near(msg: String, expected: Double, actual: Double) {
        assertEquals(msg, expected, actual, 1e-9 * maxOf(1.0, Math.abs(expected)))
    }

    @Test
    fun todos_los_casos_coinciden_con_la_referencia() {
        for ((i, c) in CASES.withIndex()) {
            val stName = c.status
            val st: Status? = if (stName == null) null else Status.valueOf(stName)
            val p = GridPlanner.plan(c.price, c.support, c.resistance, c.tol, c.valid, c.touches, c.path, c.minNotional, st, GridSettings(c.capital, c.target, c.onTotal, c.fee))
            assertEquals("caso $i feasible", c.feasible, p.feasible)
            assertEquals("caso $i grids", c.grids, p.grids)
            near("caso $i lower", c.lower, p.lower)
            near("caso $i upper", c.upper, p.upper)
            near("caso $i step", c.step, p.stepPct)
            near("caso $i net", c.net, p.netPct)
            near("caso $i order", c.order, p.orderUsdt)
            near("caso $i profit", c.profit, p.profitPerCycleUsdt)
            near("caso $i cycles", c.cycles, p.cyclesPerDay)
            near("caso $i daily", c.daily, p.dailyProfitUsdt)
            assertEquals("caso $i warnings", c.warnings, p.warnings.size)
        }
    }
}
''' % (len(VARIANTES), ",\n".join(casos))
dest = os.path.join(os.path.dirname(__file__), "..", "app", "src", "test", "java", "com", "gridsscanner", "pro")
open(os.path.join(dest, "GridPlannerGoldenTest.kt"), "w", encoding="utf-8").write(kt); print("generado con", len(VARIANTES), "casos")

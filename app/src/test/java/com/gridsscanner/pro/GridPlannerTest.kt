package com.gridsscanner.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas del planificador de grid (espejo de reference/test_grid.py). */
class GridPlannerTest {
    private fun plan(
        price: Double = 100.0, support: Double = 98.0, resistance: Double = 102.0, tol: Double = 0.5, valid: Boolean = true, touches: Int = 3,
        path: Double = 20.0, minNotional: Double = 5.0, status: Status? = Status.OPTIMAL,
        capital: Double = 1000.0, target: Double = 0.5, onTotal: Boolean = false, fee: Double = 0.10
    ): GridPlan = GridPlanner.plan(price, support, resistance, tol, valid, touches, path, minNotional, status, GridSettings(capital, target, onTotal, fee))

    @Test
    fun rango_con_tolerancia() {
        val r = plan()
        assertEquals(97.5, r.lower, 1e-9)
        assertEquals(102.5, r.upper, 1e-9)
    }

    @Test
    fun el_numero_de_grids_es_el_mayor_que_cumple_el_objetivo() {
        val r = plan()
        assertTrue(r.feasible)
        assertEquals(6, r.grids)
        assertTrue(r.netPct >= 0.5)
    }

    @Test
    fun neto_es_paso_menos_comisiones_y_margen() {
        val r = plan()
        assertEquals(r.stepPct - 0.2 - 0.05, r.netPct, 1e-12)
    }

    @Test
    fun orden_y_ganancia_por_ciclo() {
        val r = plan()
        assertEquals(1000.0 / r.grids, r.orderUsdt, 1e-9)
        assertEquals(r.orderUsdt * r.netPct / 100.0, r.profitPerCycleUsdt, 1e-9)
        assertEquals(r.netPct / r.grids, r.profitPerCycleOfTotalPct, 1e-9)
    }

    @Test
    fun objetivo_sobre_el_capital_total_da_menos_grids() {
        val cel = plan()
        val tot = plan(onTotal = true)
        assertTrue(tot.grids < cel.grids)
        assertEquals(2, tot.grids)
        assertTrue(tot.profitPerCycleOfTotalPct >= 0.5)
    }

    @Test
    fun mas_comision_o_mas_objetivo_dan_menos_grids() {
        assertTrue(plan(fee = 0.2).grids < plan(fee = 0.075).grids)
        assertTrue(plan(target = 1.0).grids < plan(target = 0.5).grids)
    }

    @Test
    fun el_capital_limita_el_numero_de_grids() {
        val r = plan(capital = 20.0)
        assertEquals(3, r.grids)
        assertTrue(r.orderUsdt >= 5.5)
    }

    @Test
    fun capital_insuficiente() {
        val r = plan(capital = 4.0)
        assertFalse(r.feasible)
        assertTrue(r.warnings.any { it.contains("Capital insuficiente") })
    }

    @Test
    fun un_rango_que_no_cubre_las_comisiones_no_es_viable() {
        val r = plan(support = 99.95, resistance = 100.05, tol = 0.02)
        assertFalse(r.feasible)
        assertTrue(r.netPct < 0.0)
        assertTrue(r.warnings.any { it.contains("no cubre las comisiones") })
    }

    @Test
    fun un_objetivo_inalcanzable_informa_el_maximo_posible() {
        val r = plan(support = 99.0, resistance = 101.0, tol = 0.3, target = 3.0)
        assertFalse(r.feasible)
        assertTrue(r.warnings.any { it.contains("Lo máximo posible") })
    }

    @Test
    fun advertencias() {
        assertTrue(plan(price = 120.0).warnings.any { it.contains("FUERA") })
        assertTrue(plan(price = 97.8).warnings.any { it.contains("borde") })
        assertTrue(plan(status = Status.EXIT).warnings.any { it.contains("NO recomienda") })
        assertTrue(plan(valid = false).warnings.any { it.contains("fiable") })
        assertTrue(plan(touches = 1).warnings.any { it.contains("pocos toques") })
        assertTrue(plan(path = 0.5).warnings.any { it.contains("pocos ciclos") })
        assertTrue(plan().warnings.isEmpty())
    }

    @Test
    fun ciclos_y_ganancia_diaria() {
        val r = plan(path = 20.0)
        assertEquals(20.0 / r.stepPct / 2.0, r.cyclesPerDay, 1e-9)
        assertEquals(r.cyclesPerDay * r.profitPerCycleUsdt, r.dailyProfitUsdt, 1e-9)
        assertEquals(0.0, plan(path = Double.NaN).cyclesPerDay, 0.0)
    }

    @Test
    fun rango_invalido_no_es_viable() {
        assertFalse(plan(support = 0.0, resistance = 0.0, tol = 0.0).feasible)
    }

    @Test
    fun recorrido_diario_del_precio() {
        val x = List(200) { i ->
            val c = if (i % 2 == 0) 100.0 else 101.0
            Candle(i.toLong(), 100.0, 101.0, 99.0, c, 1.0)
        }
        assertEquals(24.0, Levels.pathPctPerDay(x), 0.15)
    }

    @Test
    fun todo_es_finito_con_distintas_configuraciones() {
        for (cap in listOf(10.0, 100.0, 5000.0)) {
            for (t in listOf(0.2, 0.5, 1.0)) {
                for (tot in listOf(false, true)) {
                    val r = plan(capital = cap, target = t, onTotal = tot)
                    for (v in listOf(r.stepPct, r.netPct, r.orderUsdt, r.profitPerCycleUsdt, r.cyclesPerDay, r.dailyProfitUsdt)) assertTrue(v.isFinite())
                }
            }
        }
    }
}

package com.gridsscanner.pro

import org.junit.Assert.assertEquals
import org.junit.Test

/** ARCHIVO GENERADO por reference/generate_grid_tests.py (no editar a mano): compara GridPlanner con la referencia Python en 20 casos. */
class GridPlannerGoldenTest {
    private data class Case(
        val price: Double, val support: Double, val resistance: Double, val tol: Double, val valid: Boolean, val touches: Int, val path: Double,
        val minNotional: Double, val status: String?, val capital: Double, val target: Double, val onTotal: Boolean, val fee: Double,
        val feasible: Boolean, val grids: Int, val lower: Double, val upper: Double, val step: Double, val net: Double, val order: Double,
        val profit: Double, val cycles: Double, val daily: Double, val warnings: Int
    )

    private val CASES = listOf(
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 11.9475690420339, 11.688512899152538, 0),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, true, 0.1, true, 2, 97.5, 102.5, 2.532046272472848, 2.282046272472848, 500.0, 11.410231362364241, 3.949374902313217, 45.063281372108484, 1),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 20.0, 0.5, false, 0.1, true, 3, 97.5, 102.5, 1.6809862294489057, 1.4309862294489057, 6.666666666666667, 0.09539908196326038, 5.948888708789958, 0.5675185215201674, 0),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 4.0, 0.5, false, 0.1, false, 0, 97.5, 102.5, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1),
        Case(100.0, 99.95, 100.05, 0.02, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, false, 1, 99.93, 100.07, 0.14009806864803132, -0.1099019313519687, 1000.0, -1.099019313519687, 71.3785714285828, 0.0, 1),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.075, true, 7, 97.5, 102.5, 0.7169927520081738, 0.5169927520081737, 142.85714285714286, 0.7385610742973912, 13.947142383227325, 10.30081646193505, 0),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.2, true, 5, 97.5, 102.5, 1.005227214699723, 0.5552272146997229, 200.0, 1.1104544293994458, 9.947999669892697, 11.04680029709657, 0),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 1.0, false, 0.1, true, 4, 97.5, 102.5, 1.2581089456409156, 1.0081089456409156, 250.0, 2.5202723641022886, 7.948437243569334, 20.032226722769163, 0),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "EXIT", 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 11.9475690420339, 11.688512899152538, 1),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, null, 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 11.9475690420339, 11.688512899152538, 0),
        Case(120.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 11.9475690420339, 11.688512899152538, 1),
        Case(97.8, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 11.9475690420339, 11.688512899152538, 1),
        Case(100.0, 98.0, 102.0, 0.5, false, 0, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 11.9475690420339, 11.688512899152538, 1),
        Case(100.0, 98.0, 102.0, 0.5, true, 1, 20.0, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 11.9475690420339, 11.688512899152538, 1),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 0.5, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, true, 6, 97.5, 102.5, 0.8369903504903827, 0.5869903504903826, 166.66666666666666, 0.9783172508173043, 0.29868922605084747, 0.2922128224788134, 1),
        Case(100.0, 98.0, 102.0, 0.5, true, 3, 20.0, 5.0, "OPTIMAL", 5000.0, 0.3, false, 0.1, true, 9, 97.5, 102.5, 0.5572180564675054, 0.30721805646750544, 555.5555555555555, 1.7067669803750303, 17.946295680716435, 30.630144887893838, 0),
        Case(64300.0, 62100.0, 66500.0, 210.0, true, 3, 3.4, 5.0, "OPTIMAL", 1000.0, 0.5, false, 0.1, true, 10, 61890.0, 66710.0, 0.7527817719277203, 0.5027817719277203, 100.0, 0.5027817719277203, 2.258290600802736, 1.1354273497993157, 0),
        Case(0.0468, 0.0452, 0.0488, 0.0004, true, 3, 9.5, 1.0, "OPTIMAL", 300.0, 0.6, false, 0.075, true, 11, 0.0448, 0.0492, 0.8553233843749543, 0.6553233843749542, 27.272727272727273, 0.1787245593749875, 5.5534550870150285, 0.9925388134355438, 0),
        Case(1.55, 1.5, 1.58, 0.01, true, 3, 6.0, 5.0, "OPTIMAL", 500.0, 0.4, true, 0.1, true, 3, 1.49, 1.59, 2.1888751452250927, 1.9388751452250927, 166.66666666666666, 3.2314585753751546, 1.370566981193208, 4.4289304245028305, 1),
        Case(100.0, 99.0, 101.0, 0.3, true, 3, 20.0, 5.0, "OPTIMAL", 1000.0, 3.0, false, 0.1, false, 1, 98.7, 101.3, 2.634245187436668, 2.384245187436668, 1000.0, 23.84245187436668, 3.796153846153859, 90.50961538461536, 1)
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

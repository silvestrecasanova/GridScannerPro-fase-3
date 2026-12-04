import unittest, math
import grid_ref as G

def P(**k):
    d = dict(price=100.0, support=98.0, resistance=102.0, tolerance=0.5, valid_range=True, touches=3, path_pct_day=20.0, min_notional=5.0, status="OPTIMAL",
             capital=1000.0, target_pct=0.5, target_on_total=False, fee_pct=0.10); d.update(k); return G.plan(**d)

class TestGrid(unittest.TestCase):
    def test_rango_con_tolerancia(self):
        r = P(); self.assertAlmostEqual(r["lower"], 97.5); self.assertAlmostEqual(r["upper"], 102.5)
    def test_n_maximo_que_cumple_el_objetivo_por_celda(self):
        r = P(); self.assertTrue(r["feasible"]); self.assertEqual(r["grids"], 6)
        self.assertGreaterEqual(r["netPct"], 0.5)                                           # cumple
        n7 = math.expm1(math.log(102.5 / 97.5) / 7) * 100 - 0.2 - 0.05; self.assertLess(n7, 0.5)   # con 7 ya no cumpliría
    def test_neto_es_paso_menos_comisiones_y_margen(self):
        r = P(); self.assertAlmostEqual(r["netPct"], r["stepPct"] - 0.2 - 0.05, places=12)
    def test_orden_y_ganancia_por_ciclo(self):
        r = P(); self.assertAlmostEqual(r["orderUsdt"], 1000.0 / r["grids"]); self.assertAlmostEqual(r["profitPerCycleUsdt"], r["orderUsdt"] * r["netPct"] / 100)
        self.assertAlmostEqual(r["profitPerCycleOfTotalPct"], r["netPct"] / r["grids"])
    def test_objetivo_sobre_el_capital_total_da_menos_grids(self):
        cel = P(); tot = P(target_on_total=True); self.assertLess(tot["grids"], cel["grids"]); self.assertGreaterEqual(tot["profitPerCycleOfTotalPct"], 0.5)
        self.assertEqual(tot["grids"], 2)
    def test_mas_comision_menos_grids(self):
        self.assertLess(P(fee_pct=0.2)["grids"], P(fee_pct=0.075)["grids"])
    def test_objetivo_mayor_menos_grids(self):
        self.assertLess(P(target_pct=1.0)["grids"], P(target_pct=0.5)["grids"])
    def test_capital_limita_el_numero_de_grids(self):
        r = P(capital=20.0); self.assertEqual(r["grids"], 3); self.assertGreaterEqual(r["orderUsdt"], 5.5)
    def test_capital_insuficiente(self):
        r = P(capital=4.0); self.assertFalse(r["feasible"]); self.assertTrue(any("Capital insuficiente" in x for x in r["warnings"]))
    def test_rango_que_no_cubre_comisiones(self):
        r = P(support=99.95, resistance=100.05, tolerance=0.02); self.assertFalse(r["feasible"]); self.assertLess(r["netPct"], 0); self.assertTrue(any("no cubre las comisiones" in x for x in r["warnings"]))
    def test_objetivo_inalcanzable_informa_el_maximo(self):
        r = P(support=99.0, resistance=101.0, tolerance=0.3, target_pct=3.0); self.assertFalse(r["feasible"]); self.assertTrue(any("Lo máximo posible" in x for x in r["warnings"]))
    def test_advertencias(self):
        self.assertTrue(any("FUERA" in x for x in P(price=120.0)["warnings"])); self.assertTrue(any("borde" in x for x in P(price=97.8)["warnings"]))
        self.assertTrue(any("NO recomienda" in x for x in P(status="EXIT")["warnings"])); self.assertTrue(any("fiable" in x for x in P(valid_range=False)["warnings"]))
        self.assertTrue(any("pocos toques" in x for x in P(touches=1)["warnings"])); self.assertTrue(any("pocos ciclos" in x for x in P(path_pct_day=0.5)["warnings"]))
        self.assertEqual(P()["warnings"], [])
    def test_ciclos_y_ganancia_diaria(self):
        r = P(path_pct_day=20.0); self.assertAlmostEqual(r["cyclesPerDay"], 20.0 / r["stepPct"] / 2.0); self.assertAlmostEqual(r["dailyProfitUsdt"], r["cyclesPerDay"] * r["profitPerCycleUsdt"])
        self.assertEqual(P(path_pct_day=float("nan"))["cyclesPerDay"], 0.0)
    def test_rango_invalido(self): self.assertFalse(P(support=0.0, resistance=0.0, tolerance=0.0)["feasible"])
    def test_recorrido_diario(self):
        x = [(i, 100.0, 101.0, 99.0, 100.0 if i % 2 == 0 else 101.0, 1.0) for i in range(200)]
        self.assertAlmostEqual(G.path_pct_per_day(x), 24.0, delta=0.15)
    def test_todo_finito(self):
        for cap in (10, 100, 5000):
            for t in (0.2, 0.5, 1.0):
                for tot in (False, True):
                    r = P(capital=cap, target_pct=t, target_on_total=tot)
                    for k in ("stepPct", "netPct", "orderUsdt", "profitPerCycleUsdt", "cyclesPerDay", "dailyProfitUsdt"): self.assertTrue(math.isfinite(r[k]), (cap, t, tot, k))

if __name__ == "__main__": unittest.main(verbosity=2)

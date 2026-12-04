"""
Planificador de grid (referencia en Python). Kotlin lo replica en GridPlanner.kt; las pruebas de Kotlin se generan desde aquí.

Modelo (grid GEOMÉTRICO simplificado, órdenes límite):
  - Rango recomendado = [soporte - tolerancia, resistencia + tolerancia]  (tolerancia = media ATR de 1h)
  - Cada escalón sube un % constante  s = (superior/inferior)^(1/N) - 1
  - Un ciclo = comprar en un nivel y vender en el siguiente.
        ganancia neta del ciclo (%) = s - 2*comisión - margen        (se calcula sobre lo invertido en esa celda)
  - Objetivo del usuario, dos formas:
        "por celda":      neto >= objetivo
        "sobre el total": neto / N >= objetivo      (= la ganancia del ciclo, como % del capital total)
  - N = el MAYOR número de grids que cumple el objetivo, limitado por el capital (cada orden >= mínimo del par * 1.1).
Todos los porcentajes se expresan en "puntos porcentuales" (0.5 = 0.5%).
"""
import math

MARGIN_PCT = 0.05        # colchón por ciclo para deslizamiento / llenados parciales / redondeos de precio y cantidad
MAX_GRIDS = 100
NOTIONAL_BUFFER = 1.1

def path_pct_per_day(candles_1h, bars=168):
    """Recorrido medio diario del precio (suma de |variación| de los cierres de 1h, en %), últimos `bars` movimientos (7 días)."""
    closes = [k[4] for k in candles_1h[-(bars + 1):]]
    if len(closes) < 2: return float("nan")
    total = sum(abs(closes[i] / closes[i - 1] - 1.0) for i in range(1, len(closes))) * 100.0
    return total / ((len(closes) - 1) / 24.0)

def plan(price, support, resistance, tolerance, valid_range, touches, path_pct_day, min_notional, status,
         capital, target_pct, target_on_total, fee_pct, margin_pct=MARGIN_PCT):
    w = []
    lower = max(support - tolerance, support * 0.5); upper = resistance + tolerance
    base = dict(feasible=False, lower=lower, upper=upper, grids=0, stepPct=0.0, feesPct=2 * fee_pct, marginPct=margin_pct, netPct=0.0, orderUsdt=0.0,
                profitPerCycleUsdt=0.0, profitPerCycleOfTotalPct=0.0, cyclesPerDay=0.0, dailyProfitUsdt=0.0)
    if not (upper > lower > 0):
        base["warnings"] = ["No hay un rango válido para calcular el grid."]; return base
    if not valid_range: w.append("El escáner no encontró un rango fiable (soportes y resistencias poco definidos).")
    elif touches < 2: w.append("El rango tiene pocos toques en sus límites (%d): es débil." % touches)
    if status is not None and status not in ("OPTIMAL", "GOOD"): w.append("El escáner NO recomienda activar grid en este mercado ahora (estado: %s)." % status)
    if price < lower or price > upper: w.append("El precio actual está FUERA del rango recomendado: el grid no arrancaría equilibrado.")
    else:
        pos = (price - lower) / (upper - lower)
        if pos <= 0.1 or pos >= 0.9: w.append("El precio está muy cerca de un borde del rango.")
    fees = 2.0 * fee_pct; log_w = math.log(upper / lower)
    def step_net(n):
        step = math.expm1(log_w / n) * 100.0; return step, step - fees - margin_pct
    n_cap = int(capital // (min_notional * NOTIONAL_BUFFER)); n_max = min(MAX_GRIDS, n_cap)
    if n_max < 1:
        w.append("Capital insuficiente: cada orden debe ser de al menos %.2f USDT (mínimo del par con 10%% de colchón)." % (min_notional * NOTIONAL_BUFFER))
        base["warnings"] = w; return base
    grids = 0
    for n in range(n_max, 0, -1):
        step, net = step_net(n); need = target_pct * n if target_on_total else target_pct
        if net >= need: grids = n; break
    feasible = grids > 0
    if not feasible:
        grids = 1; step, net = step_net(1)
        if net <= 0: w.append("Este rango no cubre las comisiones: ni con un solo escalón habría ganancia neta.")
        else: w.append("No se puede alcanzar el objetivo en este rango. Lo máximo posible es %.2f%% neto por ciclo." % net)
    step, net = step_net(grids); order = capital / grids; profit = order * net / 100.0
    cycles = path_pct_day / step / 2.0 if (path_pct_day == path_pct_day and path_pct_day > 0 and step > 0) else 0.0   # (a prueba de NaN)
    daily = cycles * profit if net > 0 else 0.0
    if feasible and cycles < 1.0: w.append("Se estiman pocos ciclos por día (%.1f): el mercado se mueve poco para este paso." % cycles)
    if feasible and target_on_total and grids <= 3: w.append("Con el objetivo medido sobre el capital total quedan pocos grids (%d); con el objetivo por celda habría más." % grids)
    base.update(feasible=feasible, grids=grids, stepPct=step, netPct=net, orderUsdt=order, profitPerCycleUsdt=profit, profitPerCycleOfTotalPct=net / grids,
                cyclesPerDay=cycles, dailyProfitUsdt=daily, warnings=w)
    return base

# Grid Scanner Pro

## Obtener el APK sin instalar nada (GitHub Actions)

1. Crea una cuenta gratuita en github.com y un repositorio nuevo (puede ser privado).
2. En el repositorio: **Add file → Upload files** y arrastra el **contenido** de esta carpeta (`app/`, `reference/`, `.github/`, los `.kts`, etc. - no la carpeta contenedora). Pulsa **Commit changes**.
   - Si la carpeta oculta `.github` no se subió, crea el archivo a mano: **Add file → Create new file**, nombre `.github/workflows/android.yml`, y pega el contenido de `android.yml`.
3. Abre la pestaña **Actions**. Si GitHub lo pide, pulsa **I understand my workflows, go ahead and enable them**.
4. Entra en **Build APK → Run workflow** (o simplemente espera: se ejecuta solo al subir archivos). Tarda unos 10-15 minutos la primera vez.
5. Al terminar (check verde), baja a **Artifacts** y descarga **GridScannerPro-debug-apk**. Descomprime el ZIP: dentro está `app-debug.apk`.
6. Pasa el APK al teléfono y ábrelo. Android pedirá permitir "instalar apps de origen desconocido" para ese navegador/gestor de archivos, y Play Protect puede avisar porque la app no viene de la tienda: es normal en APK propios.
7. También descarga **informe-de-pruebas**: ahí está el resultado real de las pruebas unitarias.

**Si el flujo falla (X roja):** abre el paso que falló, copia las últimas ~40 líneas del registro y envíaselas a quien te ayuda con el proyecto; con eso se corrige directamente.

## Estado del proyecto (Fase 3)

Ver `MEJORAS_RESPECTO_A_LA_FASE_1.txt` para el detalle completo (qué cambió, cómo se calcula el grid y qué NO está verificado).

- **Fase 1**: ADX/RSI/ATR de Wilder, motor separado y probado, filtro de pares corregido, flujo de GitHub.
- **Fase 2**: puntuación transparente y configurable, soportes/resistencias, Donchian, VWAP, detector de rupturas en 4 niveles con confirmación.
- **Fase 3**: **MI GRID** (capital, ganancia neta objetivo, comisión) y **plan de grid recomendado por par** (mínimo, máximo, número de grids, orden por grid, ganancia neta por ciclo, estimación diaria, advertencias). La lista de recomendados solo incluye mercados buenos/óptimos con objetivo alcanzable; usa el mínimo por orden real de Binance.

Pruebas: 52 en la referencia Python (`reference/`), más sus equivalentes en Kotlin generadas desde ella (se ejecutan en GitHub al compilar).

Pendiente: spread con profundidad del libro, pantallas de gráficos/historial/ajustes, servicio en primer plano y notificaciones con enfriamiento, backtesting con datos reales.

**Importante:** los umbrales por defecto NO están calibrados con datos históricos reales y las ganancias estimadas no están garantizadas.

---

# Grid Scanner Pro — proyecto Android

Aplicación Android nativa (Kotlin + Jetpack Compose) para analizar mercados de Binance Spot y clasificar condiciones de lateralización para Grid Spot. **No envía órdenes ni necesita API keys.**

## Funciones incluidas
- Consulta `exchangeInfo` y `ticker/24hr` de Binance Spot.
- Universo dinámico: hasta 100 pares `USDT` con mayor volumen cotizado en 24 h, excluyendo stablecoins, tokens apalancados, pares no negociables y pares con menos de 2.000.000 USDT de volumen cotizado en 24 h.
- Descarga velas cerradas de 15m, 1h y 4h.
- Clasificación por score 0–100 con ADX aproximado, Choppiness Index, ATR%, Bollinger Bandwidth relativo, eficiencia direccional, pendiente EMA, RSI, volumen y cercanía al borde del rango.
- Ranking de los cuatro candidatos mejor puntuados y ranking completo.
- Vigilancia manual de un rango de Grid (par USDT, límite inferior y superior).
- Alertas locales de peligro de ruptura y de proximidad/salida de los límites.
- Escaneo automático cada 5 minutos mientras la app permanece abierta; tarea de fondo con WorkManager cada 15 minutos (restricción mínima de Android para trabajo periódico).

## Importante sobre el análisis
La puntuación es un filtro cuantitativo heurístico, no una probabilidad estadística calibrada ni una garantía de rentabilidad. ADX se calcula como aproximación a partir de movimientos direccionales recientes. Antes de usar dinero real, conviene validar los umbrales con backtests y observar el comportamiento en paper trading. Las señales se calculan sobre velas cerradas para evitar cambios intravela.

La vigilancia del grid compara el precio del último escaneo con los límites guardados. En segundo plano depende de WorkManager, conectividad, restricciones de batería y permisos de notificación de Android; no es una vigilancia tick-a-tick ni garantiza entrega instantánea. El escaneo de fondo puede tardar y reintentarse si Binance limita o falla una petición.

## Compilar APK en Android Studio
1. Instala Android Studio reciente y el Android SDK Platform 35.
2. Abre la carpeta `GridScannerPro` como proyecto existente.
3. Acepta la sincronización de Gradle y espera a que descargue dependencias.
4. Selecciona **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. El APK debug normalmente queda en `app/build/outputs/apk/debug/app-debug.apk`.

Requisitos: JDK 17 o superior, Android Gradle Plugin 8.7.3, Kotlin 2.0.21.

## Parámetros iniciales
- Universo: top 100 por `quoteVolume` de 24 horas.
- Liquidez mínima: 2 millones USDT de volumen cotizado en 24 horas.
- Temporalidades: 15m, 1h y 4h.
- Escaneo en primer plano: 5 minutos.
- Escaneo periódico de fondo: 15 minutos.

## Limitaciones conocidas de esta primera versión
- No incluye gráfico de velas interactivo todavía.
- No calcula comisiones personalizadas ni rentabilidad neta por grid; el análisis clasifica la calidad del rango, no recomienda una configuración de grids.
- El aviso de rango utiliza precio de mercado del escaneo y no sustituye una supervisión continua del exchange.
- Algunos símbolos pueden omitirse si una petición falla; el estado de la pantalla muestra cuántos mercados se analizaron.

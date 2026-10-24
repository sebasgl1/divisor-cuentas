# Divisor de Cuentas

App Android para dividir la cuenta entre amigos: foto a la cuenta, cada quien marca lo suyo, propina ajustable y resumen para WhatsApp. Lleva los saldos por grupo. Todo funciona en el teléfono, sin cuentas ni servidor.

## Versión 0.2
- Foto a la cuenta (o desde la galería): el texto se lee en el mismo teléfono y se convierten las filas en productos con precio.
- Detecta la propina que ya trae la cuenta y si el impoconsumo viene incluido o se cobra aparte.
- Productos a mano, siempre gratis.
- Cada producto se marca para una o varias personas; lo compartido se divide en partes iguales sin perder pesos. Quien consumió lo mismo paga exactamente lo mismo: los pesos sueltos los absorbe quien pagó.
- Propina por porcentaje o la que ya viene; se reparte según lo que consumió cada uno.
- Redondeo opcional a $100 o $1.000.
- Grupos guardados, saldos pendientes ("le deben / debe") e historial.
- Pagos por persona: botón "Pagó" junto a quien debe, con abono parcial y a quién le pagó. Los pagos salen en el historial y se pueden borrar.
- Las cuentas guardadas se abren desde el historial para editarlas o borrarlas (las guardadas antes de esta versión se abren con la parte de cada uno).
- Compartir por WhatsApp con la llave Bre-B o Nequi para cobrar.
- Un escaneo gratis al día; el siguiente pide un video (por ahora el video es un espacio reservado).

## Pruebas de la lógica
`coretest/Main.kt` prueba la división y el lector de cuentas y los saldos con abonos (28 casos).

## Cómo obtener el APK
Cada push a `main` compila la app en GitHub Actions y la publica como versión descargable.
Enlace directo a la última versión: https://github.com/sebasgl1/divisor-cuentas/releases/latest/download/divisor-cuentas.apk

## Pendiente
- Anuncios reales con AdMob (plan aprobado, sin implementar):
  1. Banner pequeño abajo.
  2. Video con recompensa para escaneos extra.
  3. Anuncio grande solo al terminar (después de compartir o guardar), máximo 1 cada 4 horas y nunca en los primeros 2 días.
  4. "Sin anuncios por 24 horas" a cambio de un video.
  5. Más adelante, pago único para quitar anuncios.
  Nada de anuncios al abrir la app.
- Textos en inglés.

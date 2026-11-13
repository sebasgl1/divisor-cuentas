# Divisor de Cuentas

App Android para dividir la cuenta entre amigos: foto a la cuenta, cada quien marca lo suyo, propina ajustable y resumen para WhatsApp. Lleva los saldos por grupo. Todo funciona en el teléfono, sin cuentas ni servidor.

## Versión 0.5
- Guardar la cuenta con nombre ("Cumple de Santi") dentro del grupo, incluso sin terminar: queda en el historial marcada "sin terminar", no cuenta en los saldos y se abre para completarla o corregirla.
- La cuenta en curso se guarda sola: girar el teléfono, salir o que el sistema cierre la app ya no la borra. Al salir con cambios pregunta si guardar.
- El lector ya no se salta productos cuyo nombre contiene palabras como "tel", "iva" o "total" (Pastel, Coctel, Chivas, Oliva…): las palabras clave se comparan como palabras completas.
- Descuentos: se leen de la cuenta o se agregan a mano y se reparten según lo consumido. Aviso cuando la suma no coincide con el total impreso.
- Guardado seguro: escritura atómica y copia de respaldo; si el archivo se daña se recupera la copia y se avisa.
- El mensaje de Cobrar solo lista lo ocurrido desde la última vez que la persona estuvo al día.
- Foto a la cuenta (o desde la galería): el texto se lee en el mismo teléfono y se convierten las filas en productos con precio.
- Detecta la propina que ya trae la cuenta y si el impoconsumo viene incluido o se cobra aparte.
- Productos a mano, siempre gratis.
- Cada producto se marca para una o varias personas; lo compartido se divide en partes iguales sin perder pesos. Quien consumió lo mismo paga exactamente lo mismo: los pesos sueltos los absorbe quien pagó.
- Partes desiguales: al tocar un producto compartido, "¿Partes desiguales?" permite dar más partes a alguien (ej. Sebas ×2, Adri ×1). La pantalla principal no cambia.
- Propina por porcentaje o la que ya viene; se reparte según lo que consumió cada uno.
- Redondeo opcional a $100 o $1.000.
- Grupos guardados, saldos pendientes ("le deben / debe") e historial de cuentas, pagos y préstamos.
- Préstamos: "Anotar préstamo" en el grupo (quién prestó, a quién, cuánto y una nota). Suma a los saldos como cualquier deuda.
- Todo es editable: pagos y préstamos se abren desde el historial para corregirlos o borrarlos. "Ya todos pagaron" ya no congela nada: anota los pagos que dejan a todos al día (y se pueden borrar si fue un error). Los grupos saldados en versiones anteriores se convierten solos a este sistema.
- Tocar el nombre de una persona en los saldos muestra solo su historial.
- Borrar un grupo con movimientos pide escribir su nombre; quitar a alguien con saldo o historial pide confirmación.
- Cobrar por WhatsApp: botón "Cobrar" junto a quien debe; manda cuánto debe, a quién, el detalle de las cuentas, lo abonado y la llave.
- Pagos por persona: botón "Pagó" junto a quien debe, con abono parcial y a quién le pagó. Los pagos salen en el historial y se pueden borrar.
- Las cuentas guardadas se abren desde el historial para editarlas o borrarlas (las guardadas antes de esta versión se abren con la parte de cada uno).
- Varios medios de pago en "Para cobrar": cuenta bancaria (banco, ahorros/corriente, número), llave Bre-B, Nequi, Daviplata u otro, y una imagen de código QR.
- Al compartir o cobrar se eligen cuáles mandar (se recuerda la elección); el QR va como imagen en el mismo mensaje.
- Un escaneo gratis al día; el siguiente pide un video con recompensa (si no hay video disponible, se deja escanear igual).
- Anuncios de AdMob, por ahora con los IDs de PRUEBA de Google (`ads/Ads.kt` y `AndroidManifest.xml`):
  banner pequeño abajo; anuncio grande solo al terminar (al volver de compartir o al guardar), máximo 1 cada 4 horas y nunca los primeros 2 días;
  "sin anuncios por 24 horas" a cambio de un video; aviso de consentimiento de Google (UMP). Nada de anuncios al abrir la app.

## Pruebas de la lógica
`coretest/Main.kt` prueba la división, el lector de cuentas, los saldos con abonos y préstamos y las partes desiguales, las reglas de anuncios, el mensaje de cobro y los medios de pago (63 casos, incluida una factura real con impoconsumo aparte).

## Cómo obtener el APK
Cada push a `main` compila la app en GitHub Actions y la publica como versión descargable.
Enlace directo a la última versión: https://github.com/sebasgl1/divisor-cuentas/releases/latest/download/divisor-cuentas.apk

## Pendiente
- Cambiar los IDs de prueba por los de la cuenta de AdMob al pasar a producción (durante la prueba cerrada se quedan los de prueba).
- Compra única para quitar anuncios.
- Política de privacidad y app-ads.txt (GitHub Pages).
- Textos en inglés.

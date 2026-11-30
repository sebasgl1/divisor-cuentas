# Divisor de Cuentas

App Android para dividir la cuenta entre amigos: foto a la cuenta, cada quien marca lo suyo, propina ajustable y resumen para WhatsApp. Lleva los saldos por grupo. Todo funciona en el teléfono, sin cuentas ni servidor.

## Versión 0.7
- Hecha para Android 16 (targetSdk 36), como exige Google Play a las apps nuevas desde el 31 de agosto de 2026. Herramientas: AGP 8.11.1 y Gradle 8.13.
- Política de privacidad con correo de contacto: cuadra.apps@gmail.com.
- El banner se quita mientras el teclado está abierto (no queda pegado al campo donde se escribe).
- El anuncio grande después de compartir solo sale si la persona estuvo fuera al menos 8 segundos (si cancela enseguida, no sale).
- Más contraste en modo claro: verde y rojo más oscuros para que los saldos se lean bien (norma de accesibilidad 4,5:1).
- "Enviar mensajes por": directo por WhatsApp o elegir la app cada vez (WhatsApp Business, Telegram, SMS…). Se elige en la cuenta o en la pantalla principal y vale también para Cobrar.
- Opción "Incluir lo que pidió cada uno" en el mensaje de la cuenta.
- Aviso al registrar un pago mayor a lo que la persona debe.
- El guardado se hace en segundo plano: la pantalla ya no espera al teléfono en cada cambio.
- En inglés los miles van con coma ($1,000).
- Cobrar: si la persona le debe a varios, el mensaje dice cuánto a cada uno (antes decía que todo era para uno solo).
- Tus medios de pago y tu QR solo van en el mensaje si la plata es para ti ("Yo soy X"). Si no has elegido quién eres, van como antes.
- El lector entiende la cantidad en la línea de abajo ("CERVEZA CLUB" y luego "2 x 5.000   10.000") y "Cerveza x2".
- Si el teléfono ya borró la foto de la cuenta, "Ver la foto" lo dice en vez de quedarse cargando.
- Barra fija abajo en la cuenta con el total y los botones Guardar y WhatsApp/Compartir.
- "Ana", "ana" y "Ána" son la misma persona (al crear grupos, agregar personas y cambiar nombres).
- Barras del sistema de borde a borde con íconos del color correcto (`enableEdgeToEdge`).
- TalkBack: nombres claros para quitar persona, editar producto, abrir cuentas y grupos. El calendario ya no deja elegir fechas futuras.
- "Escríbenos" en la pantalla principal (cuadra.apps@gmail.com) y petición de calificación de Google Play después de 3 cuentas guardadas (máximo cada 60 días, nunca junto con un anuncio grande).
- Historial del grupo por partes (30 y "Ver más"); el lector de texto se libera después de cada escaneo.
- Paquete para Play reducido con R8 (`app/proguard-rules.pro`). Solo afecta al `.aab`: probarlo en la prueba interna de Play antes de publicar.
- Material para la ficha de Play en `docs/play/`: icono 512, imagen destacada 1024 × 500 y textos en español e inglés.

## Versión 0.6
- Cambiar el nombre de una persona sin perder su historial: toca su nombre en los saldos y "Cambiar nombre". Si al editar el grupo sale un nombre y entra otro, la app pregunta si es la misma persona.
- "Yo soy X" en la pantalla principal: cuánto te deben y cuánto debes sumando todos los grupos.
- Copia de seguridad: guardar todo en un archivo y recuperarlo en otro teléfono (pantalla principal). El código QR no va en la copia.
- Banner fijo en el borde de abajo (antes quedaba al final del desplazamiento).
- "Sin anuncios por 24 horas" solo se da si de verdad se vio el video.
- Detalles de uso: puntos de miles al escribir valores, fecha de la cuenta editable, "Guardar y agregar otro" producto, y separar "3 × Cerveza" en 3 productos.
- Español e inglés (`data/Lang.kt`, función `tr(es, en)`): sigue el idioma del teléfono y se puede cambiar en la pantalla principal.
- Preparación para Google Play: política de privacidad en `docs/privacidad.html` y paquete firmado `.aab` en el flujo de GitHub cuando existan los secretos de la llave.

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
`coretest/Main.kt` prueba la división, nombres repetidos, cobro a varias personas, el lector de cuentas, los saldos con abonos y préstamos y las partes desiguales, las reglas de anuncios, el mensaje de cobro y los medios de pago (66 casos, incluida una factura real con impoconsumo aparte).

## Cómo obtener el APK
Cada push a `main` compila la app en GitHub Actions y la publica como versión descargable.
Enlace directo a la última versión: https://github.com/sebasgl1/divisor-cuentas/releases/latest/download/divisor-cuentas.apk

## Publicar en Google Play
- Sitio público de Cuadra Apps: repo `sebasgl1/sebasgl1.github.io` (GitHub Pages). Ahí vive la política publicada, https://sebasgl1.github.io/divisor-cuentas/privacidad.html. `docs/privacidad.html` de este repo es la fuente: al cambiarla, copiarla al sitio.
- Paquete firmado: el flujo de GitHub genera `divisor-cuentas.aab` cuando el repositorio tiene los secretos `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y `KEY_PASSWORD` (llave de subida). Sin ellos solo se genera el APK de prueba.
- `app-ads.txt`: va en la raíz del sitio (https://sebasgl1.github.io/app-ads.txt, repo `sebasgl1.github.io`) cuando exista la cuenta de AdMob (necesita el código de editor `pub-…`). En la ficha de Play, el sitio web del desarrollador debe ser https://sebasgl1.github.io.
- Ficha: `docs/play/ficha.md`.
- Formulario de seguridad de datos de Play: la app no recoge datos; AdMob recoge identificador de publicidad, datos del dispositivo e interacción con anuncios.

## Pendiente
- Cuenta de Google Play y de AdMob; llave de subida y sus secretos en GitHub.
- Cambiar los IDs de prueba por los de la cuenta de AdMob al pasar a producción (durante la prueba cerrada se quedan los de prueba).
- Compra única para quitar anuncios.
- `app-ads.txt` con el código de editor de AdMob.
- La app trabaja en pesos sin decimales también en inglés (con coma de miles).

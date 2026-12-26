# Prompt v2: aplicación Android «FotoGPS Drive»

Quiero una aplicación Android nativa, en Kotlin con Jetpack Compose, llamada
**FotoGPS Drive**. Sirve para hacer fotos en campo (obra, paseos,
inspecciones) y que cada foto suba sola a una carpeta de Google Drive con sus
coordenadas GPS. Sin servidor propio: todo va del móvil a la cuenta de Google
del usuario. En la primera versión es una APK de uso personal, instalada
directamente en mi móvil, no una publicación en Google Play.

Datos del proyecto que debes usar desde el principio:

- Nombre visible: `FotoGPS Drive`.
- Paquete: `es.jsbsan.fotogpsdrive` (confírmame si ves algún problema antes
  de cambiarlo; el paquete no se puede cambiar después sin que Android trate
  la app como otra distinta).
- `minSdk 26`, `compileSdk` y `targetSdk 36` (Android 16). No uses APIs en
  beta ni subas el `targetSdk` a una versión que no hayas probado.
- Interfaz en español, textos en `strings.xml`. Sin analítica, sin publicidad
  y sin cuentas propias.

## Qué debe hacer

### 1. Cámara y GPS

- Pantalla principal: vista previa a pantalla completa con CameraX, botón de
  disparo grande, zoom con dos dedos, linterna, enfoque tocando la pantalla y
  cambio de cámara trasera/frontal si el móvil la tiene.
- Sobre la vista previa, sin tapar la escena: latitud y longitud actuales,
  precisión en metros, antigüedad de la posición en segundos e indicador de
  color: verde si la precisión es de 10 m o mejor y la posición tiene menos
  de 10 s; ámbar si la posición es peor o más antigua; rojo si no hay
  posición o la ubicación del móvil está apagada.
- La posición que se guarda es la vigente en el instante del disparo, con su
  hora propia. Nunca reutilices una posición antigua haciéndola pasar por
  actual: si tiene más de 30 s, márcala como antigua en el JSON
  (`posicion_antigua: true`) y avisa en pantalla.
- La foto se puede hacer aunque no haya GPS o no haya permiso de ubicación;
  en ese caso se avisa y la foto queda marcada «sin posición».
- No pidas permiso de ubicación en segundo plano: la ubicación solo se usa
  con la app abierta.

### 2. Guardado al disparar (inmediato, sin esperar a la nota)

Al disparar, guarda primero y pregunta después. Nunca debe perderse una foto
porque el usuario tarde en escribir la nota o cierre la app.

1. Guarda el JPEG a máxima resolución en el almacenamiento propio de la app
   y crea su registro en Room en la misma operación lógica. Si algo falla a
   mitad, no debe quedar ni un archivo huérfano sin registro ni un registro
   sin archivo: limpia lo parcial y avisa.
2. Nombre único aunque se hagan varias fotos en el mismo segundo:
   `IMG_AAAAMMDD_HHMMSS_###.jpg`, donde `###` es un correlativo de tres
   cifras dentro de ese segundo. El JSON lleva el mismo nombre base.
3. Escribe el EXIF sin estropear la orientación ni la fecha original:
   latitud, longitud, altitud con su referencia, `DateTimeOriginal`,
   `OffsetTimeOriginal`, `GPSDateStamp` y `GPSTimeStamp` en UTC, y rumbo en
   `GPSImgDirection` con `GPSImgDirectionRef`. El rumbo de la brújula es
   magnético: si no aplicas la declinación magnética, decláralo como
   magnético (`M`), no como verdadero. Si el rumbo no es fiable, déjalo vacío.
4. Genera el JSON con el mismo nombre base y estos campos:
   `schema_version` (1), `id` (UUID generado al disparar y nunca reutilizado),
   `nombre`, `fecha_hora` (ISO 8601 con zona horaria), `latitud`, `longitud`,
   `altitud_m`, `precision_m`, `rumbo_grados`, `rumbo_referencia`
   (`magnetico`/`verdadero`), `posicion_antigua`, `nota` (puede ir vacío) y
   `dispositivo` (solo fabricante y modelo; ningún identificador único del
   móvil). Los datos que no existan van como `null`, no se omiten.
5. Después de guardar, ofrece añadir una nota corta opcional sin bloquear la
   cámara: el usuario puede seguir haciendo fotos. La nota también se puede
   añadir o corregir luego desde la galería. Si la foto aún no ha subido, la
   nota actualiza el JSON local; si ya subió, actualiza el JSON de Drive con
   una petición de modificación, sin volver a subir la foto. Esta pantalla
   tras el disparo se puede desactivar en ajustes.

Aviso que debe quedar claro en ajustes: las fotos viven en el almacenamiento
propio de la app, así que no aparecen en la galería del móvil y se pierden si
se desinstala la app antes de que suban. El botón «Compartir» de la galería
es la vía para sacar una foto suelta.

### 3. Cuenta de Google y carpeta de Drive

Autenticación y autorización son dos pasos distintos; no los mezcles:

- **Autenticación:** Credential Manager (Sign in with Google) para saber qué
  cuenta es. No uses la antigua API de Google Sign-In, que está obsoleta.
- **Autorización:** `AuthorizationClient` de Google Identity para pedir el
  permiso de Drive con alcance `drive.file` y obtener el token de acceso.
  La app solo ve y toca los archivos que ella crea o que el usuario le
  entrega expresamente.
- El token de acceso caduca. En segundo plano (WorkManager) pide un token
  nuevo sin interfaz; si Google exige que el usuario intervenga, la foto pasa
  a estado «necesita iniciar sesión» y se avisa, sin reintentos infinitos y
  sin perder la cola. Nunca guardes el token en disco ni incrustes ningún
  secreto de cliente en la APK.

Carpeta destino, con `drive.file` hay dos caminos y quiero el sencillo en la
v1:

- **v1 (esto):** la propia app crea en Drive una carpeta llamada
  `FotoGPS Drive` (el usuario puede cambiar ese nombre antes de crearla) y
  guarda su identificador. Como la crea la app, tiene permiso sobre ella.
  Debe comprobar que no crea una carpeta duplicada cada vez que se reinstala
  o se vuelve a entrar: busca primero entre las carpetas que ella misma creó.
- **No en la v1:** elegir una carpeta ya existente creada fuera de la app.
  Con `drive.file` eso exige el selector de Google (Google Picker), que en
  móvil abre el navegador del sistema con un flujo OAuth propio
  (`trigger_onepick`, `allow_folder_selection`). Déjalo como mejora futura
  documentada; no pidas el alcance completo `drive`, que es restringido y
  obligaría a verificación de Google.

La cola de subida pertenece a una cuenta y a una carpeta concretas. Si el
usuario cambia de cuenta o de carpeta con fotos pendientes, pregúntale qué
hacer con ellas; nunca subas fotos pendientes a la cuenta nueva por tu cuenta.

### 4. Subida y cola sin conexión

- Cada foto y su JSON suben a la carpeta destino con el mismo nombre base.
  Usa subida reanudable de la API de Drive v3 para la foto; para el JSON
  basta una subida simple.
- **Sin duplicados:** guarda en Room el identificador de Drive de cada
  archivo en cuanto exista, y escribe el UUID de la foto en las propiedades
  de la aplicación (`appProperties`) de ambos archivos. Antes de reintentar
  una subida cuyo resultado no conste, busca en la carpeta por ese UUID: si
  el archivo ya está, adopta su identificador en vez de subir otra copia.
- Estados por foto, visibles en la galería: pendiente, subiendo, subida (con
  enlace a Drive), error reintentable, error que necesita al usuario
  (sesión caducada, carpeta borrada, Drive lleno) y sin posición.
- Cola con WorkManager: un trabajo único por foto, restricción de red,
  reintentos con espera creciente solo ante errores transitorios (sin red,
  5xx, límite de peticiones). Los errores que necesitan al usuario no se
  reintentan solos. Nada se pierde si se cierra la app o se reinicia el móvil.
- Ajustes: subir solo con red no medida (wifi) sí/no, y borrar la copia local
  tras subir sí/no (desactivado por defecto). El borrado local solo ocurre
  cuando foto **y** JSON están confirmados en Drive; se conserva la miniatura
  y el registro para que la galería siga mostrando la foto como subida.
- Notificación discreta de progreso y de errores que necesitan al usuario.
  El permiso de notificaciones es opcional: si se deniega, la app funciona
  igual.

### 5. Galería y ajustes

- Galería: lista de fotos hechas con la app (miniatura, fecha, coordenadas,
  nota y estado de subida), ordenada de más reciente a más antigua.
- Detalle: foto grande, coordenadas con precisión, nota editable, botón
  «Compartir», botón «Ver en Drive» si ya subió, botón «Reintentar» si hay
  error y enlace que abre la posición en la aplicación de mapas del móvil
  (intención `geo:`; sin clave de API de Google Maps en la v1).
- Ajustes: cuenta de Google conectada (y cerrar sesión), carpeta destino,
  nota tras disparar sí/no, subir solo con wifi sí/no, borrar local tras
  subir sí/no y precisión GPS mínima para disparar sin aviso.

## Requisitos técnicos

- Kotlin, Jetpack Compose, CameraX, FusedLocationProviderClient, WorkManager,
  API de Google Drive v3, DataStore para ajustes y Room para la cola y el
  registro de fotos. Arquitectura por capas sencilla (pantallas, casos de uso
  o repositorios, datos) sin sobreingeniería.
- Permisos: cámara, ubicación precisa (acepta también la aproximada si el
  usuario la elige) y notificaciones. Sin permiso de ubicación, la app
  funciona pero avisa de que las fotos irán sin coordenadas.
- Manejo de errores claro en español: sin red, sin espacio en el móvil,
  sesión de Google caducada, carpeta destino borrada, Drive lleno y permiso
  revocado. Cada error dice qué ha pasado y qué puede hacer el usuario.
- Icono sencillo de cámara con un pin de mapa.
- Firma: genera una clave de firma de release propia, dime dónde queda
  guardada y adviérteme de que hay que conservarla y hacerle copia de
  seguridad, porque sin ella no se puede actualizar la app instalada. Todas
  las versiones que me entregues deben ir firmadas con la misma clave.

## Lo que necesito de Google Cloud (guíame paso a paso)

Cuando lleguemos a la fase de Drive, dime los pasos exactos, uno a uno, para:

1. Crear el proyecto en Google Cloud y activar la API de Google Drive.
2. Configurar la pantalla de consentimiento OAuth y añadir mi cuenta como
   usuaria de prueba si el proyecto queda en modo de prueba.
3. Crear el cliente OAuth de tipo Android con el paquete
   `es.jsbsan.fotogpsdrive` y la huella SHA-1 de la clave de firma. Ten en
   cuenta que la huella de depuración y la de release son distintas: dime
   cuál estás usando en cada APK que me entregues y registra las dos si hace
   falta.

## Fases de construcción

Trabaja por fases y no pases a la siguiente hasta que la anterior compile y
funcione. En cada fase entrégame el proyecto completo, la APK compilada y
firmada, cómo compilarla con Gradle y una lista corta de pruebas manuales.

1. **Fase 1 — Cámara y GPS:** vista previa, disparo con guardado inmediato,
   coordenadas en pantalla y en el EXIF, JSON junto a la foto, nota opcional
   sin bloquear y guardado local. Pruebas: tres fotos seguidas en el mismo
   segundo sin que se pisen los nombres; una foto sin permiso de ubicación;
   comprobar EXIF y JSON de las tres.
2. **Fase 2 — Drive:** autenticación, autorización `drive.file`, creación de
   la carpeta por la app y subida de foto y JSON. Prueba: la foto aparece en
   la carpeta de Drive con su JSON y sin duplicados al reintentar.
3. **Fase 3 — Cola:** WorkManager, estados, reintentos sin red y al volver la
   conexión, sesión caducada y carpeta borrada. Prueba: modo avión, dos
   fotos, quitar el modo avión y ver cómo suben solas; cerrar la app a mitad
   de subida y comprobar que no se duplica nada.
4. **Fase 4 — Galería y ajustes:** lista con estados, detalle con enlace a
   mapas, nota editable con actualización del JSON en Drive y ajustes
   completos.

Además de las pruebas manuales, deja pruebas automáticas mínimas de lo que
más duele si se rompe: nombres únicos, generación del JSON, escritura y
lectura del EXIF y transiciones de estado de la cola con un Drive simulado.

---

*Versión 2, revisada el 26 de diciembre de 2026 a partir del prompt original
de Chiqui. Cambios principales: guardado inmediato antes de la nota, nombres
únicos, autenticación y autorización separadas, carpeta creada por la app en
la v1 en vez de selector de carpetas, subida sin duplicados y firma de
release propia.*

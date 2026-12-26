# FotoGPS Drive

Aplicación Android nativa (Kotlin + Jetpack Compose + CameraX) para hacer
fotos en campo con coordenadas GPS y subirlas solas a una carpeta de Google
Drive, sin servidor propio. Repositorio: https://github.com/jsbsan/FotoGPSDrive

El diseño completo está en
[`docs/prompt-app-foto-gps-drive-v2.md`](docs/prompt-app-foto-gps-drive-v2.md)
y se construye por fases: no se pasa a la siguiente hasta que la anterior
compila y se prueba en el móvil.

## Estado: fase 1 (v0.1.0) — cámara y GPS

Incluido en esta fase:

- Vista previa a pantalla completa con CameraX, botón de disparo grande,
  zoom con dos dedos, linterna, enfoque tocando la pantalla y cambio de
  cámara trasera/frontal si el móvil la tiene.
- Overlay GPS con latitud, longitud, precisión en metros, antigüedad de la
  posición y semáforo: verde si la precisión es de 10 m o mejor y la posición
  tiene menos de 10 s; ámbar si es peor o más antigua; rojo sin posición o
  con la ubicación apagada. La foto se puede hacer sin GPS y queda marcada
  «sin posición». Posición de más de 30 s = `posicion_antigua: true`.
- Guardado inmediato al disparar (antes de la nota): JPEG a máxima resolución
  en el almacenamiento propio de la app, registro en Room, EXIF con
  coordenadas, altitud, fechas y rumbo magnético, y JSON acompañante
  (`schema_version` 1) con el mismo nombre base
  `IMG_AAAAMMDD_HHMMSS_###.jpg/.json`, único aunque haya varias fotos en el
  mismo segundo.
- Nota opcional tras disparar sin bloquear la cámara, editable después;
  se puede desactivar en ajustes.
- Lista mínima de fotos hechas con detalle, compartir foto y compartir JSON
  (adelanto de la fase 4 solo para poder comprobar EXIF y JSON en la prueba,
  porque las fotos viven en el almacenamiento propio y no salen en la
  galería del móvil).

Todavía no incluido (fases siguientes): inicio de sesión con Google, subida a
Drive (fase 2), cola sin conexión con WorkManager (fase 3) y galería/ajustes
completos (fase 4). La arquitectura y el esquema de Room ya están preparados
para ello (estados de subida e identificadores de Drive en la tabla `fotos`).

Datos del proyecto: paquete `es.jsbsan.fotogpsdrive`, `minSdk 26`,
`compileSdk`/`targetSdk 36`, interfaz en español (`strings.xml`), sin
analítica ni publicidad.

## Cómo compilar

Requisitos: JDK 17 o 21 y Android SDK con la plataforma android-36 y
build-tools 36.0.0. Con Android Studio basta abrir el proyecto; por línea de
comandos:

```bash
# local.properties debe apuntar a tu SDK, p. ej.:
# sdk.dir=/home/usuario/Android/Sdk
./gradlew testDebugUnitTest assembleRelease
```

La APK queda en `app/build/outputs/apk/release/app-release.apk`.

Versiones usadas en la fase 1: Gradle 8.14.3, Android Gradle Plugin 8.13.0,
Kotlin 2.2.10, Compose BOM 2025.08.00, CameraX 1.4.2, Room 2.7.2,
DataStore 1.1.7, Play Services Location 21.3.0, ExifInterface 1.4.1.

## Firma de release

La APK de release se firma con una clave propia. **El keystore y sus
contraseñas no están en este repositorio ni deben subirse nunca** (el
`.gitignore` los excluye). La compilación busca las credenciales en
`keystore.properties` en la raíz del proyecto (ignorado por git) o en
`../fotogps-drive-signing/keystore.properties`, con este formato:

```properties
storeFile=/ruta/fuera/del/repo/fotogpsdrive-release.jks
storePassword=...
keyAlias=fotogpsdrive
keyPassword=...
```

Sin ese archivo, `assembleRelease` genera la APK sin firmar.

> ⚠️ **Copia de seguridad de la clave:** guarda el keystore y su contraseña
> en un sitio seguro y con copia (gestor de contraseñas, disco externo…).
> Sin esa clave no se puede actualizar la app ya instalada en el móvil:
> Android solo acepta actualizaciones firmadas con la misma clave, y habría
> que desinstalar (perdiendo las fotos guardadas en la app) para instalar
> una versión firmada con otra.

La huella SHA-1 del certificado de firma es el dato que pedirá Google Cloud
al crear el cliente OAuth de Android en la fase 2.

## Pruebas manuales de la fase 1 (en el móvil)

1. **Instalar** la APK `FotoGPS-Drive-fase1-v0.1.0.apk` (Android pedirá
   permitir instalar aplicaciones de esa fuente; es normal fuera de Play).
2. **Permisos:** al abrir, concede cámara y ubicación precisa. Comprueba que
   la vista previa se ve a pantalla completa y que el overlay GPS pasa de
   rojo a ámbar/verde con coordenadas, precisión y antigüedad.
3. **Tres fotos seguidas** lo más rápido que puedas: deben guardarse las tres
   sin pisarse (nombres `..._001`, `..._002`, `..._003` si caen en el mismo
   segundo). Prueba también zoom con dos dedos, linterna, enfoque tocando y
   cambio de cámara.
4. **Nota:** tras una foto, escribe una nota y guárdala; haz otra y pulsa
   «Sin nota». En Ajustes desactiva «Pedir nota tras disparar» y comprueba
   que ya no aparece.
5. **Foto sin permiso de ubicación:** en Ajustes del móvil → Aplicaciones →
   FotoGPS Drive → Permisos, quita la ubicación. La app debe seguir haciendo
   fotos, avisar de que irán sin coordenadas y marcarlas «sin posición».
   Vuelve a conceder el permiso después.
6. **Comprobar EXIF y JSON:** en la lista de fotos (icono de galería), abre
   una foto y usa «Compartir foto» y «Compartir JSON» para enviártelos
   (correo, Drive, Archivos…). El JSON debe traer `schema_version`, `id`,
   `fecha_hora` con zona horaria, coordenadas, precisión, rumbo y nota; la
   foto debe llevar las coordenadas en el EXIF (se ven en las propiedades de
   la foto en cualquier visor que muestre ubicación).

## Licencia

La del repositorio (archivo `LICENSE`).

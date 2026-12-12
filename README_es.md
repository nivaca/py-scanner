py-scanner
==========

Una app de Android que convierte páginas en archivos PDF con la cámara del
teléfono: encuentra la página en la foto, la endereza, la limpia y vuelve
buscable su texto, todo en el teléfono, sin mandar nada a ninguna parte.

*Read in English: [README.md](README.md).*

**Estado:** en uso. La primera versión, la 1.0, salió el 11 de diciembre de
2026; la más nueva está siempre en la
[página de versiones](https://github.com/nivaca/py-scanner/releases). Más
abajo se dice lo que hace.


Lo que hace
-----------

- **Captura.** El contorno de la página, en vivo, sobre la imagen de la
  cámara, estable de un cuadro a otro; la foto se toma sola cuando la
  página está quieta, o con el disparador (también con las teclas de
  volumen); zoom con dos dedos; varias páginas en un mismo documento;
  fotos importadas de la galería.
- **Encontrar la página.** Una pequeña red neuronal que distingue el papel
  de lo que lo rodea (el modelo de segmentación de FairScan, bajo la GPL),
  y el método clásico de OpenCV (bordes y contornos) cuando la red no está
  segura. Las cuatro esquinas siempre se pueden mover a mano, con una lupa.
- **Limpieza.** La página enderezada, con sus proporciones reales; sin
  sombras ni el color de la luz; en color, en gris, en gris suave, en blanco
  y negro, y un modo para pizarras; o solo enderezada, en color o en gris.
  Nada toca la foto: el recorte, los giros y el modo son datos de la
  página, y la foto se guarda tal como llegó, también la importada.
- **Texto.** El reconocimiento del texto con Tesseract, en el teléfono. El
  inglés y el español vienen con la app; los otros 121 idiomas se eligen
  en el panel del reconocimiento del texto, con su nombre en el idioma del teléfono, y se
  descargan cuando se piden; cada archivo se comprueba contra una suma
  conocida. El
  texto va en el PDF como una capa invisible, para buscarlo y copiarlo. Se
  lee en segundo plano, después de mostrar la página y nunca con la cámara
  abierta; la exportación del PDF espera lo que falte.
- **Salida.** PDF de varias páginas (las de blanco y negro, pequeñas, con
  la compresión de fax CCITT Grupo 4) o JPEG; se comparte con otras apps o
  se guarda en cualquier carpeta, también en una que vigile una app de
  sincronización (Nextcloud, Syncthing).
- **Revisión.** Tras las fotos, las páginas una a una, grandes, que se
  pasan con el dedo y se amplían con dos dedos o un doble toque, y una
  tira con todas para saltar a cualquiera;
  herramientas para repetir la foto, recortar, girar, cambiar el filtro o
  borrar; el nombre del documento, que toma el PDF; «Exportar», y
  «Reiniciar» para empezar de cero.
- **Orden.** Una página mantenida pulsada se arrastra a otro sitio, o
  queda elegida; las elegidas se borran juntas o se llevan al principio o
  al final. El documento entero se puede invertir, ordenar por la fecha de
  las fotos o intercalar sus anversos y reversos, para hojas impresas por
  las dos caras. Un borrado, o un cambio del orden, se puede deshacer.

No hay cuenta, ni nube propia, ni límite de páginas. El lápiz que en la
foto apenas se ve sigue tenue tras la limpieza, y en blanco y negro las
fotografías impresas en una página quedan solo esbozadas; para esas
páginas es mejor el gris, o el original.


Instalación
-----------

Necesita Android 10 o más nuevo y un teléfono con procesador ARM (como
casi todos). Usa la cámara, e internet solo para descargar los datos de un
idioma para el reconocimiento de texto, cuando se pida. El APK firmado está
en las [versiones de GitHub](https://github.com/nivaca/py-scanner/releases)
y en mi repositorio de F-Droid (`https://nivaca.codeberg.page/fdroid/repo`);
el código de cada versión, firmado, está también en Zenodo:
[10.5281/zenodo.25104482](https://doi.org/10.5281/zenodo.25104482) (este DOI lleva siempre a la versión más
nueva).


Compilación
-----------

Necesita un JDK (17 o más nuevo) y el SDK de Android con la plataforma 37.2
(las bibliotecas de AndroidX más nuevas piden compilar con ella; la app
sigue apuntando a Android 16, la API 36). No tiene código nativo propio:
OpenCV y LiteRT vienen ya compilados de Maven Central. La compilación baja
el modelo que encuentra la página (el de FairScan, 4,9 MB, de sus versiones
en GitHub) y los datos del inglés y del español para Tesseract
(tessdata_fast, 6,4 MB), y se detiene si una suma SHA-256 no es la
esperada, así que la primera compilación necesita internet. Tesseract
viene compilado de JitPack (Tesseract4Android). Escriba la ruta del SDK en
`local.properties` (`sdk.dir=/home/yo/Android/Sdk`), o defina
`ANDROID_HOME`. Con un teléfono conectado y la depuración USB activa, o con
un emulador en marcha (`installDebug` instala en todos los dispositivos
conectados; para uno solo, compile con `./gradlew assembleDebug` y use
`adb -s SERIE install -r app/build/outputs/apk/debug/app-debug.apk`):

    ./gradlew installDebug
    adb shell am start -n io.github.nivaca.pyscanner/.MainActivity

La versión debug lleva también OpenCV, LiteRT y Tesseract para x86_64,
para que funcione en el emulador; la versión release lleva solo las dos de
ARM, y pesa unos 43 MB (5 del modelo, 6 de los datos de dos idiomas).
`./gradlew assembleRelease -PwithX86` añade x86_64 también a la release,
para probarla en el emulador. `adb logcat -s PageAnalyzer`
muestra cuánto tarda el análisis de cada cuadro. Una prueba corre el modelo
de verdad en el dispositivo: `./gradlew connectedDebugAndroidTest`.

El código está en dos partes. `app/` es la app de Android (Kotlin, Jetpack
Compose, CameraX). `imageprocessing/` es el tratamiento de las imágenes, en
Kotlin para la JVM, con la API de Java de OpenCV y nada de Android, para
que sus pruebas corran en el ordenador, con el OpenCV de escritorio.
`tools/test.sh` corre todas las pruebas a la vez: las de las dos partes, en
la JVM, y las de las herramientas de publicación, en Python.


Versiones y firmas
------------------

`./gradlew assembleRelease` hace el APK release, reducido con R8, y lo copia a
`dist/py-scanner-VERSIÓN.apk`, en lugar de los anteriores. Solo sale firmado
si en la raíz del proyecto existe el archivo `keystore.properties`, con las
claves `storeFile`, `storePassword`, `keyAlias` y `keyPassword`; ni la clave
ni ese archivo están en git. Sin ellos, el APK release sale sin firmar, como
en el servidor de compilación de F-Droid.

La copia de `dist/` lleva también una firma OpenPGP,
`dist/py-scanner-VERSIÓN.apk.asc`, si gpg tiene la clave secreta del proyecto
(la de todos mis programas; su mitad pública es
[GPG-KEY-py-scanner.asc](GPG-KEY-py-scanner.asc)). La variable
`PY_SCANNER_GPG_KEY` nombra otra clave; sin la clave, la compilación lo dice
y deja solo la firma de Android. Para comprobar una versión:

    gpg --import GPG-KEY-py-scanner.asc
    gpg --verify py-scanner-VERSIÓN.apk.asc py-scanner-VERSIÓN.apk
    gpg --verify SHA256SUMS.asc SHA256SUMS && sha256sum -c SHA256SUMS
    apksigner verify --print-certs py-scanner-VERSIÓN.apk

El SHA-256 del certificado de Android es
`58cb9fd8d6a9b846278db3eab2bdd79c445e3e0d9657c907da498074fbc82b48`.

Una versión nueva se publica con una orden, después de escribir lo nuevo
bajo `## Unreleased` en `CHANGELOG.md` y `## Sin publicar` en
`CHANGELOG_es.md`:

    python3 tools/release.py [--version X.Y] [--dry-run] [--yes]

Primero corre todas las pruebas, y se detiene si alguna falla. Sube
`versionCode` y `versionName` (de 1.0 a 1.1, salvo que `--version` diga
otra cosa; la primera vez publica la versión escrita en
`app/build.gradle.kts`), pone en esas dos secciones la versión y la fecha
de hoy, pone la versión en `docs/` y escribe las notas para las tiendas.
Confirma los cambios (`vX.Y`), firma la etiqueta y compila el APK firmado
desde la etiqueta, como lo necesita F-Droid; si la compilación falla,
deshace la confirmación y la etiqueta. Escribe `build/release/SHA256SUMS`
y su firma `SHA256SUMS.asc`, y comprueba cada firma, y la de la etiqueta,
como lo haría quien baja la versión, con solo la clave pública; si alguna
falla, no publica nada. Luego sube `main` y la etiqueta a `origin`
(GitHub), crea allí la versión con el APK, `SHA256SUMS`, sus `.asc` y la
clave pública, con notas sacadas del registro de cambios, pone el APK en mi
repositorio de F-Droid y publica en Zenodo el código de la etiqueta.
Pregunta antes de cambiar nada, y `--dry-run` solo dice lo que haría.
Necesita `gh`, `gpg` con la clave del proyecto, un `main` limpio y
`keystore.properties`. Si se detiene después de etiquetar, al correrlo de
nuevo publica lo que falte, y una versión que GitHub dejó como borrador
recibe sus archivos y se publica. Al final borra `build/release/` y
`build/zenodo/`, porque GitHub y Zenodo ya tienen esos archivos; en
`dist/` quedan solo el APK y su firma.

A las bibliotecas nativas nunca se les quitan los símbolos, en ninguna
máquina: Gradle los quita solo donde encuentra su propio NDK, así que el
APK dependería de la máquina que lo compiló, y la compilación de F-Droid
no coincidiría con la publicada.


F-Droid
-------

La descripción, el icono, las notas de cada versión y, más adelante, las
capturas para F-Droid están en `fastlane/metadata/android/` (en inglés y en
español). La receta de compilación para el repositorio de F-Droid es
`fdroid/io.github.nivaca.pyscanner.yml`: compila la etiqueta `vVERSIÓN`
desde la carpeta `app` y encuentra las versiones nuevas por sus etiquetas.
`tools/check_reproducible.py [VERSIÓN]` comprueba, como lo haría F-Droid,
que la etiqueta se compila de nuevo en el APK de la versión, salvo la
firma.


Documentación
-------------

- Cómo se hizo: [docs/DESCRIPCIÓN_es.md](docs/DESCRIPCIÓN_es.md) (en
  inglés, [docs/DESCRIPTION.md](docs/DESCRIPTION.md)).
- El software libre que usa, y los escáneres libres que se estudiaron antes
  de escribirla: [docs/TERCEROS_es.md](docs/TERCEROS_es.md).
- Los cambios de cada versión: [CHANGELOG_es.md](CHANGELOG_es.md).


Licencia
--------

py-scanner es software libre: puede redistribuirlo y modificarlo bajo los
términos de la Licencia Pública General de GNU publicada por la Free
Software Foundation, ya sea la versión 3 de la licencia o (a su elección)
cualquier versión posterior (`GPL-3.0-or-later`; véase [LICENSE](LICENSE)).

El APK lleva también el modelo de FairScan para encontrar la página,
© Pierre-Yves Nicolas, bajo la GPL 3; [OpenCV](https://opencv.org) 4.12.0,
© el equipo de OpenCV y colaboradores, LiteRT, © Google, Tesseract 5.5.1 y
sus datos, © Google, compilado por Tesseract4Android, © Adaptech s.r.o.,
las bibliotecas de AndroidX (Jetpack Compose, CameraX, Activity,
Lifecycle), © Google y el Android Open Source Project, y la [biblioteca
estándar de Kotlin](https://kotlinlang.org), © JetBrains y colaboradores,
todas bajo la licencia Apache 2.0; y, con Tesseract, Leptonica
(BSD-2-Clause), libpng (libpng-2.0) y libjpeg (IJG): este software se basa
en parte en el trabajo del Independent JPEG Group. Los textos de todas
estas licencias están en [`LICENSES/`](LICENSES) y dentro del APK.

Nicolas Vaughan, nicolasvaughan@proton.me

# py-scanner 1.0: descripción

## Análisis

py-scanner es una app de Android que convierte papel en archivos PDF con la
cámara del teléfono: encuentra la página en la foto, la endereza, la limpia
y vuelve buscable su texto, todo en el teléfono. La empezó Nicolas Vaughan
en diciembre de 2026; está en construcción y aún no tiene versiones
publicadas.

Los requisitos se escribieron antes que el código, en cuatro grupos. La
captura: el contorno de la página en vivo sobre la imagen de la cámara, la
foto tomada sola cuando la página está quieta, varias páginas por
documento, fotos importadas de la galería. La limpieza: la página
enderezada con sus proporciones reales, sin sombras ni el color de la luz,
en color, gris o blanco y negro, y un modo para pizarras. El texto:
reconocido en el teléfono, en inglés, en español y en los idiomas que se
descarguen, y guardado en el PDF como una capa invisible. La salida: PDF o
JPEG, compartidos o guardados en cualquier carpeta. Y una lista de lo que
no debe haber: cuenta, nube propia, límite de páginas, rastreadores, copia
de seguridad en la nube de documentos que pueden ser privados.

Antes de escribir código se estudiaron siete escáneres libres para
Android: FairScan (GPL 3), MakeACopy (Apache 2.0), OSS Document Scanner
(MIT), OpenNoteScanner, CleanSCAN, doc-skanner y LiveEdgeDetection. De ese
estudio salieron las dos decisiones mayores. La página se encontrará con
el modelo de segmentación de FairScan (una red neuronal pequeña, bajo la
GPL 3, que separa el papel de lo demás) y, cuando la red dude, con el
método clásico de OpenCV, que basta sobre un fondo oscuro pero falla con
papel blanco sobre una mesa clara. El texto se reconocerá con Tesseract,
con el inglés y el español dentro de la app y los demás idiomas
descargados a pedido; PaddleOCR lee mejor, pero añade casi 100 MB al APK.

## Diseño

El código está en dos módulos. `app/` es la app de Android, en Kotlin, con
Jetpack Compose para la ventana y CameraX para la cámara.
`imageprocessing/` es el tratamiento de las imágenes, en Kotlin para la JVM,
con la API de Java de OpenCV y nada de Android: así sus pruebas corren en
el ordenador, con el OpenCV de escritorio que publica OpenPnP, mientras la
app lleva el OpenCV para Android, que tiene la misma API. La idea viene de
FairScan, igual que la forma de declararla en Gradle, que se leyó y se
siguió.

El dato central es el contorno de una página (`Quad`): cuatro esquinas,
siempre en el orden arriba a la izquierda, arriba a la derecha, abajo a la
derecha, abajo a la izquierda, en píxeles de la imagen. Con él se calculan
el área, la convexidad, la distancia de sus ángulos al ángulo recto y el
tamaño de la página enderezada; `Perspective` endereza la parte de la foto
que encierra.

La página la encuentra el modelo de segmentación de FairScan, que corre
LiteRT; si el modelo no está seguro, mira también el método clásico de
OpenCV (`ClassicDetector`), y `PageDetector` elige. Todo lo que rodea al
modelo (su entrada, su salida, el paso del mapa de probabilidades a cuatro
esquinas) está en `imageprocessing/`, con pruebas; en la app quedan solo la
carga del modelo (`PageModel`) y el análisis de cada cuadro de la cámara
(`PageAnalyzer`), que entrega el contorno en coordenadas de 0 a 1 de la
zona visible para dibujarlo encima de la imagen.

Por ahora la app muestra la vista de la cámara con el contorno de la
página, pide el permiso explicando para qué es y carga OpenCV. No usa
internet ni hace copias de seguridad en la nube; FairScan sí las deja activas, y de ahí salió la
decisión de quitarlas.

A diferencia de las demás apps del autor, que no usan AndroidX, esta lo
necesita: CameraX es la única forma razonable de manejar la cámara, y
Compose la de dibujar sobre su imagen. Las versiones más nuevas de Compose
y de Activity piden compilar con la API 37.1 o posterior; la app se compila
con la 37.2 y sigue apuntando a la 36, como las otras.

## Implementación

Está escrita en Kotlin 2.4, con el Android Gradle Plugin 9.5 y Gradle 9.9.
Las bibliotecas son OpenCV 4.12.0 (la que F-Droid ya compila en FairScan,
según su receta en fdroiddata), LiteRT 1.4.1, Jetpack Compose 1.13 con
Material 3, CameraX 1.6.2 y, en las pruebas, OpenCV 4.9 de OpenPnP, JUnit 4
y AndroidX Test. Sin contar las licencias, la documentación y el envoltorio
de Gradle, tiene 54 archivos propios y unas 4750 líneas: 470 de Kotlin en
la app, 860 en el tratamiento de imágenes (320 de ellas, de FairScan), 600
en sus pruebas y 2220 en las herramientas de publicación y sus pruebas.

### Encontrar la página

El modelo (DeepLabV3+ con MobileNetV2, 4,9 MB) lo entrenó y publicó bajo la
GPL Pierre-Yves Nicolas, autor de FairScan. La compilación lo baja y
comprueba su SHA-256. Su guion de entrenamiento muestra dos detalles: la
entrada se normaliza con la media y la desviación de ImageNet, y la salida
son logits, sin sigmoide. El paso del mapa a cuatro esquinas es
`ContourOrientation.kt`, copiado de FairScan: parte el contorno en tramos
de dirección estable, ajusta una recta a los cuatro más largos y toma sus
cortes. El mapa se corta en 0,5, 0,7 y 0,9, y gana el contorno que mejor
concuerda con todo el mapa; esa concordancia es la confianza. El contorno
se muestra cuando lleva tres cuadros quieto, y luego sigue a medias los
nuevos para no temblar.

### El orden de las esquinas

Varios de los escáneres estudiados ordenan las esquinas por cuadrantes, o
por x + y e y − x, y las confunden cuando la página está girada unos 45°.
`Quad.of` las ordena por su ángulo alrededor del centro, en el sentido de
las agujas del reloj, y empieza por la de menor x + y; si dos empatan (una
página a 45° justos), gana la de menor y, de modo que el orden no depende
del de entrada.

La distancia de un contorno a un rectángulo se mide como en el ejemplo
`squares.cpp` de OpenCV: por el mayor coseno de sus ángulos, 0 en un
rectángulo. De allí la tomaron CleanSCAN y OSS Document Scanner.

### El enderezado

`Perspective.straighten` calcula la transformación de perspectiva de las
cuatro esquinas a un rectángulo y la aplica con interpolación cúbica, que
deja más nítida la letra pequeña. El tamaño de salida toma el lado más
largo de cada par de lados opuestos, para no perder detalle, como
OpenNoteScanner, que sigue la transformación de cuatro puntos difundida por
el tutorial de PyImageSearch de Adrian Rosebrock; una
estimación de las proporciones reales, con la distancia focal de la
cámara, llegará más adelante.

### El tamaño del APK

La biblioteca de OpenCV es grande, y Android guarda las bibliotecas nativas
sin comprimir: la primera compilación debug pesaba 142 MB, 56 de ellos del
OpenCV para x86_64, que trae las rutinas IPP de Intel. El APK release lleva
solo las compilaciones para ARM, las de los teléfonos, comprimidas, y pesa
unos 20 MB (29 con el modelo y LiteRT); la versión debug añade x86_64 para el emulador. Sigue habiendo
un solo APK para todos los teléfonos, como en las demás apps del autor.

### Compilaciones reproducibles

Gradle quita los símbolos de las bibliotecas nativas solo si encuentra su
propia versión del NDK. En otra máquina, como la de F-Droid, el APK saldría
distinto; por eso la compilación los conserva siempre.

## Validación

Hay 47 pruebas, que `tools/test.sh` corre en paralelo, y una más que corre
en un teléfono o el emulador. 23 son del tratamiento de imágenes, en la
JVM: seis de la geometría (el orden de las esquinas en sus 24
permutaciones, en un rectángulo girado de 0° a 85° y en una página a 45°
justos; el área, la convexidad, los ángulos, el tamaño enderezado y el
escalado); tres del enderezado de una página dibujada en perspectiva, con
una marca que debe salir arriba a la izquierda; seis de lo que rodea al
modelo (la normalización y el orden de su entrada, el paso de logits a
probabilidades, una página hallada con sus esquinas a menos de 3 puntos de
256, también con un dedo sobre una esquina, y nada en un mapa vacío o en
una mancha); cuatro del método clásico, sobre fotos dibujadas con texto,
luz desigual y ruido (mesa oscura, mesa gris, página girada 40°, y nada de
fiar en ruido puro); y cuatro de la elección y el suavizado. Tres son de
los recursos de la app (los textos en los dos idiomas, los apóstrofos, las
licencias) y 21 de `tools/zenodo.py`. La prueba en el dispositivo corre el
modelo de verdad con LiteRT sobre una foto dibujada: en el emulador, las
esquinas salieron a 1,2 píxeles de su sitio, con confianza 0,98, en 124 ms.

La detección se midió también sobre fotos reales: las 180 de validación
del conjunto de datos de FairScan, con el modelo corrido en Python y sus
mapas pasados por el código en Kotlin. Con un solo corte se hallaron 175
páginas y 157 bien (solapamiento con la página marcada a mano de 0,9 o
más); con los tres cortes, 178 y 159, con un solapamiento medio de 0,945.
El método clásico halló 65. Esas fotos no pueden usarse con fines
comerciales y quedan fuera del proyecto.

La app se probó además en el emulador (Android 16, x86_64): la petición del
permiso, la imagen de la cámara, OpenCV 4.12.0 cargado, los textos en
español y, en la habitación virtual de su cámara, sin página a la vista,
ningún contorno, con unos 260 ms por cuadro.

## Plataforma

Funciona en Android 10 (API 29) o más nuevo, en teléfonos con procesador
ARM de 64 o de 32 bits. Necesita una cámara para fotografiar, aunque se
instala también sin ella, porque las páginas podrán venir de la galería.
No necesita internet, salvo para descargar los datos de un idioma del
reconocimiento de texto, cuando se pida. Pide solo el permiso de la
cámara.

## Ambiente

Fue desarrollado en Fedora 45, con el JDK 25, el SDK de Android (plataforma
37.2, build-tools 36.1) y el emulador de Android 16. El código estará en
GitHub (<https://github.com/nivaca/py-scanner>), y las versiones, cuando
las haya, en sus versiones de GitHub, en el repositorio de F-Droid del autor
(`https://nivaca.codeberg.page/fdroid/repo`) y en Zenodo.

Se compila con `./gradlew assembleDebug` y se instala con
`./gradlew installDebug`; `tools/test.sh` corre las pruebas y
`python3 tools/release.py` publica una versión. La clave de firma va
fuera de git, en `keystore.properties`. La app no guarda ajustes por
ahora. El contacto del autor es <nicolasvaughan@proton.me>.

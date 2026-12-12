# py-scanner 1.2: descripción

## Análisis

py-scanner es una app de Android que convierte papel en archivos PDF con la
cámara del teléfono: encuentra la página en la foto, la endereza, la limpia
y vuelve buscable su texto, todo en el teléfono. La empezó Nicolas Vaughan
en diciembre de 2026, y su primera versión, la 1.0, salió el 11 de
diciembre; hace todo el recorrido, de la foto al PDF con texto.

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
de seguridad en la nube de documentos que pueden ser privados. Más tarde
se sumó un quinto grupo, el orden de las páginas: moverlas, elegir varias,
borrarlas con la posibilidad de deshacerlo y ordenar el documento entero.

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
`imageprocessing/` es el tratamiento de las imágenes y la escritura del PDF,
en Kotlin para la JVM, con la API de Java de OpenCV y nada de Android: así
sus pruebas corren en el ordenador, con el OpenCV de escritorio que publica
OpenPnP, mientras la app lleva el OpenCV para Android, que tiene la misma
API. La idea viene de FairScan, igual que la forma de declararla en Gradle,
que se leyó y se siguió.

El dato central es el contorno de una página (`Quad`): cuatro esquinas,
siempre en el orden arriba a la izquierda, arriba a la derecha, abajo a la
derecha, abajo a la izquierda, en píxeles de la imagen. La página la
encuentra el modelo de segmentación de FairScan, que corre LiteRT; si el
modelo duda, mira también el método clásico de OpenCV
(`ClassicDetector`), y `PageDetector` elige. En la app quedan la carga del
modelo (`PageModel`), la búsqueda en una foto (`PageFinder`) y el análisis
de cada cuadro de la cámara (`PageAnalyzer`).

La app tiene seis pantallas: la cámara, la revisión, las páginas, el
editor de esquinas, los ajustes y el OCR. La revisión muestra las páginas una a
una, con una tira de todas, el nombre del documento (que da nombre al
PDF), las herramientas, «Reiniciar» y «Exportar». `ScannerViewModel` guarda el documento en curso y hace el
trabajo pesado fuera del hilo principal, dos tareas a la vez como mucho
(el texto se lee aparte), y
deja sin hacer el de una página que cambió después.
Un documento es una lista de páginas (`Page`): la foto, su
contorno, si se encontró o se puso a mano, la distancia focal, el filtro,
el giro, la fecha de la foto, y la página ya hecha con sus palabras;
`DocumentStore` lo guarda en disco. El orden se cambia en la cuadrícula de
las páginas (`PagesScreen`), con funciones puras de `Order.kt`, y el
último cambio queda guardado en `ScannerViewModel` para deshacerlo. `PageProcessor` hace cada página: proporciones reales
(`Proportions`), enderezado (`Perspective`), limpieza (`Enhance`) y giro.
`PdfWriter` escribe el PDF, `CcittG4` comprime las páginas en blanco y
negro, `Ocr` reconoce el texto con Tesseract y `Settings` guarda el filtro
inicial, el papel del PDF, si se reconoce el texto y en qué idiomas.

La vista previa, el análisis y la foto tienen la forma del sensor, 4:3, y
la vista la muestra entera: el contorno cae en su sitio y la foto es lo
que se ve. La foto se toma con el disparador, con las teclas de volumen o
sola (`AutoShutter`), cuando la página se queda quieta, idea de OSS
Document Scanner. Abajo hay tres huecos iguales: la galería, el
disparador en el centro y la última página, que lleva a la cuadrícula;
con el teléfono apaisado, los mandos van en columnas a los lados.
Arriba, «Reiniciar» empieza de cero: borra las páginas y el nombre y
detiene la importación; cada escaneo lleva un número, y el trabajo de uno anterior
que termine después no añade páginas. La foto, de unos 12 megapíxeles, se
guarda como la entrega la cámara, sin girarla ni comprimirla otra vez (el
giro queda en la página), y la página se busca en una copia que libjpeg
descomprime ya reducida; el disparador queda libre enseguida. Si en una foto no se halla la página, el editor de
esquinas se abre enseguida, con asas en las esquinas y en el medio de los
lados y una lupa bajo el dedo, ideas de doc-skanner.

La app no hace copias de seguridad en la nube, porque los documentos
pueden ser privados; FairScan sí las deja activas, y de ahí salió la
decisión de quitarlas. Usa internet solo para bajar los datos de un idioma.

A diferencia de las demás apps del autor, que no usan AndroidX, esta lo
necesita: CameraX es la única forma razonable de manejar la cámara, y
Compose la de dibujar sobre su imagen. Las versiones más nuevas de Compose
y de Activity piden compilar con la API 37.1 o posterior; la app se compila
con la 37.2 y sigue apuntando a la 36, como las otras.

## Implementación

Está escrita en Kotlin 2.4, con el Android Gradle Plugin 9.5 y Gradle 9.9.
Usa OpenCV 4.12.0, LiteRT 1.4.1, Tesseract4Android 4.9.0 (Tesseract 5.5.1),
Jetpack Compose 1.13 con Material 3 y CameraX 1.6.2; en las pruebas,
OpenCV 4.9 (OpenPnP), JUnit 4 y AndroidX Test. Sin licencias,
documentación ni el envoltorio de Gradle, son 91 archivos propios y unas
10 190 líneas: 3770 de Kotlin en la app, 1820 en el tratamiento de imágenes
(320 de FairScan), 1170 en sus pruebas y 2220 en las herramientas de
publicación.

### Encontrar la página

El modelo (DeepLabV3+ con MobileNetV2, 4,9 MB) lo entrenó Pierre-Yves
Nicolas, autor de FairScan; la compilación lo baja y comprueba su SHA-256.
Su entrada se normaliza como en ImageNet, y su salida son logits. `ContourOrientation.kt`, de FairScan, ajusta
rectas a los cuatro tramos más largos del contorno y toma sus cortes. El
mapa se corta en 0,5, 0,7 y 0,9, y gana el contorno que mejor concuerda
con él.

### Proporciones y limpieza

`Proportions` sigue a Zhang y He (2007): de las cuatro esquinas y la
distancia focal saca la razón real entre ancho y alto. La focal la da la
cámara o la EXIF de una foto importada; si no, se estima con las esquinas
o se supone de 0,75 del lado mayor. `Enhance` divide cada canal por la
luz del papel, que `PaperLight` mide solo en el papel: en una copia de 256
píxeles sin letras, una zona cerrada por bordes nítidos (una franja, una
foto) es papel solo si tiene su color, y la sombra, de borde suave, sigue
unida a él; bajo lo impreso, la luz se rellena con una convolución
normalizada. El blanco y negro usa el umbral local de Sauvola (k = 0,15),
y lo muy oscuro queda negro.

### El PDF

`PdfWriter` lo escribe sin bibliotecas. Las páginas en color o gris van
como JPEG sin recomprimir; las de blanco y negro, con la compresión de fax
del grupo 4, cuyo codificador sigue la recomendación T.6 de la UIT. La capa de texto imita la de Tesseract: una
fuente de glifos vacíos, copiada de Tesseract, y cada palabra en su caja,
estirada a su ancho e invisible.

### El texto

Los datos son los de tessdata_fast, en un commit fijo. El inglés y el
español van en el APK; los otros 121 idiomas se bajan desde su pantalla y
se comprueban con su tamaño y su SHA-256, según una tabla del APK
(`assets/tessdata.tsv`). El texto se lee sobre la imagen ya hecha.

### El documento

Fotos y páginas hechas van a la carpeta privada de la app, con un índice
JSON que se escribe entero y se renombra. Nada toca la foto:
recorte, giros y filtro son datos de la página, que se rehace desde ella.
La de la cámara se guarda tal cual; la importada, copiada byte a byte,
con el giro de su EXIF aparte (solo una en espejo va derecha, en PNG).
Repetir una foto se puede deshacer. Lo que ya no usa ninguna página se
borra al abrir la app. Dos dedos amplían la página en la revisión
y la cámara, cuyo zoom multiplica la focal.

### El orden de las páginas

Una página mantenida pulsada se arrastra a otro sitio. El arrastre se
escribió tras leer el ejemplo de AndroidX
(`LazyGridDragAndDropDemo.kt`, Apache 2.0), pero sigue al dedo y no al
centro de la página. Soltada sin moverla, la página queda elegida; las
elegidas se borran juntas o van al principio o al final. El documento se
invierte, se ordena por la fecha de la foto (en las importadas, la de la
EXIF, con su zona horaria) o intercala anversos y reversos, estos al
revés si se le dio la vuelta al montón. Borrar no pregunta: una barra
ofrece deshacerlo, y los archivos se van cuando se cierra.

### El tamaño del APK

Android guarda sin comprimir las bibliotecas nativas, y la primera
compilación debug pesaba 142 MB, 56 de ellos del OpenCV para x86_64. El APK
release lleva solo las compilaciones para ARM, comprimidas: unos 43 MB con
el modelo, LiteRT, Tesseract y los datos de dos idiomas; la debug añade
x86_64. Gradle
quita los símbolos nativos solo si encuentra su propio NDK; para que el APK
no dependa de la máquina, la compilación los conserva siempre.

## Validación

Hay 86 pruebas, que `tools/test.sh` corre en paralelo, y una más que corre
en un teléfono o el emulador. 45 son del tratamiento de imágenes, en la
JVM: seis de la geometría (el orden de las esquinas en sus 24
permutaciones, en un rectángulo girado de 0° a 85° y en una página a 45°
justos; el área, la convexidad, los ángulos, el tamaño y el escalado); tres
del enderezado; seis de lo que rodea al modelo; cuatro del método clásico,
sobre fotos dibujadas con texto, sombra y ruido; cuatro de la
elección y el suavizado; cuatro de las proporciones (una hoja A4 proyectada
en varias posturas da 210 / 297 con un error de 0,005, o de 0,01 con la
focal estimada); ocho de la limpieza (papel blanco y texto oscuro pese a
una sombra y una luz amarilla; el gris suave, más claro que el gris; el
original en gris, igual a la foto en gris; una franja verde que sigue
verde; una fila gris que conserva su texto en blanco y negro; una zona
negra); una de la reducción al descomprimir una foto; tres de la foto automática; tres de la
compresión de fax, que el lector de TIFF de Java debe devolver píxel a
píxel; y tres del PDF. Cuatro son de los recursos de la app (los textos y
los plurales en los dos idiomas, los apóstrofos, las licencias), seis del
orden de las páginas (mover, llevar al principio o al final, intercalar
anversos y reversos, leer las fechas de la EXIF), cuatro de los nombres
de los idiomas, tres de cuánto se reduce la foto al leerla, tres del zoom y 21 de
`tools/zenodo.py`. La prueba en el dispositivo corre el modelo de verdad:
en el emulador, las esquinas salieron a 1,2 píxeles de su sitio, con
confianza 0,98, en 124 ms.

La detección se midió también sobre las 180 fotos de validación del
conjunto de datos de FairScan, con el modelo corrido en Python y sus mapas
pasados por el código en Kotlin: con los tres cortes se hallaron 178
páginas, 159 bien (solapamiento con la página marcada a mano de 0,9 o
más), con un solapamiento medio de 0,945; el método clásico halló 65. Esas
fotos no pueden usarse con fines comerciales y quedan fuera del proyecto.
Las 117 que tienen marcadas sus esquinas sirvieron después para ajustar la
limpieza, primero en una copia del código en Python: con la luz medida
solo en el papel, las franjas, los recuadros y las páginas de color
conservan su color, y las sombras se van igual; en blanco y negro, el
texto sobre filas grises y recuadros claros queda. La versión en Kotlin
difiere de la de Python en menos de un nivel de color de media.

La app se probó además en el emulador (Android 16, x86_64): fotos con el
disparador y con la tecla de volumen; el editor de esquinas, abierto solo
ante una foto sin página; tres fotos importadas de la galería; los filtros;
un PDF guardado con el diálogo de Android, sin errores para `qpdf --check`
y con su texto recuperado por `pdftotext`; el francés
bajado; el zoom, con toques de `sendevent`; y el orden de seis páginas, arrastradas,
elegidas, borradas y vueltas, invertidas, ordenadas por fecha e
intercaladas, cada vez comprobado en el índice del documento. Allí
aparecieron y se corrigieron cinco fallos: una foto girada dos veces (OpenCV aplicaba el giro de la EXIF y
luego la app el de CameraX), una pulsación de volumen perdida antes de que
la cámara estuviera lista, una página cuyo archivo se borró mientras se
escribía, y, solo en la versión release, un PDF sin páginas, porque R8
había movido de paquete la clase que buscaba la fuente por una ruta
relativa; y la cuadrícula, que al invertir el orden saltaba al final
siguiendo a la página que estaba arriba. La lectura del texto en segundo
plano se probó con tres páginas densas importadas: hechas en 2,9 s, sin
texto mientras la cámara siguió abierta, y un PDF compartido enseguida,
que esperó el texto con su línea de avance y salió con 11 páginas y su
texto. Cinco fotos importadas (JPEG girada por la EXIF, PNG, HEIC, en espejo
y de 64 megapíxeles) quedaron con el SHA-256 de la galería, salvo la de
espejo, guardada derecha.

## Plataforma

Funciona en Android 10 (API 29) o más nuevo, en teléfonos con procesador
ARM de 64 o de 32 bits. Necesita una cámara para fotografiar, aunque se
instala también sin ella, porque las páginas pueden venir de la galería.
No necesita internet, salvo para descargar los datos de un idioma del
reconocimiento de texto, cuando se pida. Pide solo el permiso de la
cámara; el de internet, que declara para esas descargas, Android lo
concede sin preguntar.

## Ambiente

Fue desarrollado en Fedora 45, con el JDK 25, el SDK de Android (plataforma
37.2, build-tools 36.1) y el emulador de Android 16. El código está en
GitHub (<https://github.com/nivaca/py-scanner>), y las versiones en sus
versiones de GitHub, en el repositorio de F-Droid del autor
(`https://nivaca.codeberg.page/fdroid/repo`) y en Zenodo (DOI de concepto
10.5281/zenodo.25104482, que lleva siempre a la versión más nueva).

Se compila con `./gradlew assembleDebug` y se instala con
`./gradlew installDebug`, que instala en todos los dispositivos conectados
(para uno solo, `adb -s SERIE install`); `tools/test.sh` corre las pruebas
y `python3 tools/release.py` publica una versión. La clave de firma va
fuera de git, en `keystore.properties`. Los ajustes de la app se guardan
en sus preferencias (`settings`), y el documento en curso, en su carpeta
privada (`files/document/`), de donde no sale salvo al exportarlo. El
contacto del autor es <nicolasvaughan@proton.me>.

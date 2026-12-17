# Registro de cambios

Los cambios de py-scanner, un escáner de documentos para Android. El código
está en [GitHub](https://github.com/nivaca/py-scanner).

## Sin publicar

- El depósito de Zenodo lleva el código de la etiqueta en un `.zip`
  (`py-scanner-VERSIÓN-source.zip`, hecho con `git archive`), con su firma,
  un `SHA256SUMS` firmado y la clave pública; antes era un `.tar.gz`.
  `tools/zenodo.py` sigue aceptando un depósito con `.tar.gz`, como los
  borradores de antes.

## 1.4 — 2026-12-11

- Una ventana «Acerca de», desde los ajustes: la versión, qué hace la app, su autor, su licencia y la dirección de su código; y las licencias de lo que el APK lleva de otros, con el texto entero de cada una.

## 1.3 — 2026-12-11

- La limpieza distingue lo impreso de la luz: las franjas, los recuadros, las fotos y las páginas impresas en color conservan su color en lugar de palidecer, sin halos en sus bordes, y las sombras se siguen yendo, también cuando la sombra tiene otro color que el papel iluminado.
- El blanco y negro juzga cada punto según lo que lo rodea: el texto sobre filas grises y recuadros claros queda, el borde de una sombra dura ya no se vuelve una línea negra, y las zonas oscuras grandes siguen negras.
- Dos modos más de limpieza: gris suave, que quita las sombras sin oscurecer los tonos medios (para el lápiz y las fotografías), y original en gris, la página solo enderezada y pasada a gris.
- Nada se pierde: las fotos importadas de la galería se guardan tal como llegan, byte a byte y en su formato, en lugar de reducirse y comprimirse otra vez; la página se hace con la foto entera cuando su tamaño lo pide; y repetir una foto se puede deshacer, pues la anterior se guarda hasta entonces.
- Zoom con dos dedos en la cámara, de 1× al máximo que permite, con una etiqueta que dice cuánto; un doble toque vuelve a 1×. Las proporciones reales tienen en cuenta el zoom.
- Zoom en la revisión: dos dedos amplían la página hasta cinco veces, un dedo la mueve mientras está ampliada, y un doble toque acerca o vuelve a la página entera; ampliada, se lee con toda su resolución.

## 1.2 — 2026-12-11

- El reconocimiento del texto tiene su propio panel: arriba el interruptor, luego los idiomas, primero los que están en uso, después los que ya están en el teléfono y al final los que se pueden bajar, con un buscador. Los ajustes dicen en una línea si está activado y con qué idiomas.
- Los idiomas llevan su nombre en el idioma del teléfono, también las variantes (chino simplificado o tradicional, serbio en alfabeto latino, texto vertical…), en lugar de los códigos de Tesseract.
- Una descarga pregunta antes, muestra su avance, se puede detener y sigue aunque se deje la pantalla; siempre queda al menos un idioma en uso.
- El alemán en Fraktur ya no aparece dos veces: la segunda entrada era un enlace de 20 bytes, no unos datos, y no se podía bajar.

## 1.1 — 2026-12-11

- Una página se muestra en cuanto su imagen está hecha, sin esperar su texto: el texto se lee después, en segundo plano, de a una página, y nunca con la cámara abierta.
- La exportación del PDF espera el texto que falte por leer, y dice cuántas páginas lo tienen; compartir las imágenes no lo espera.
- Cuando cambian los idiomas, solo se vuelve a leer el texto; las imágenes no se rehacen.

## 1.0 — 2026-12-11

- La primera versión: un escáner de documentos que funciona sin internet
  (solo se bajan otros idiomas para el texto), hecho solo con software
  libre, en inglés y en español.
- La página hallada en vivo en la cámara, con el modelo de segmentación de
  FairScan (corrido con LiteRT) o, si el modelo no está seguro, con el
  método clásico de OpenCV; la foto tomada con el disparador, las teclas de
  volumen, o sola cuando la página se queda quieta; hasta 50 fotos
  importadas de la galería.
- Las esquinas movidas a mano, con asas en las esquinas y los lados y una
  lupa; la página enderezada con sus proporciones reales, según la
  distancia focal de la cámara.
- Limpieza en color, gris, blanco y negro, para pizarras, o ninguna, para
  una página o para todas.
- El texto reconocido con Tesseract, en inglés y en español y en otros 124
  idiomas que se bajan cuando se eligen y se comprueban por su SHA-256,
  puesto en el PDF como una capa invisible.
- PDF en A4 o carta, con las páginas en blanco y negro comprimidas como un
  fax (CCITT grupo 4), con el nombre del documento; guardado en cualquier
  carpeta, o compartido como PDF o como imágenes.
- La revisión del escaneo: las páginas una a una, una tira con todas,
  herramientas para repetir la foto, recortar, girar, filtrar y borrar, y
  la exportación en una hoja; junto a la página con el teléfono apaisado.
- El orden de las páginas: arrastradas en una cuadrícula; varias elegidas,
  para borrarlas o llevarlas al principio o al final; el documento
  invertido, ordenado por la fecha de las fotos, o con anversos y reversos
  intercalados; un borrado o un cambio de orden se deshace desde una barra.
- «Reiniciar» empieza de cero; el documento se conserva al cerrar la app.
- La foto siguiente se puede tomar enseguida: el JPEG de la cámara se
  guarda tal cual, y la página se busca en una copia reducida.

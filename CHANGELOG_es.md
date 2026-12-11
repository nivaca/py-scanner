# Registro de cambios

Los cambios de py-scanner, un escáner de documentos para Android. El código
está en [GitHub](https://github.com/nivaca/py-scanner).

## Sin publicar

- La primera versión está en construcción. Por ahora: la vista de la
  cámara, con el permiso pedido y explicado; el contorno de la página
  dibujado en vivo encima, hallado por el modelo de segmentación de FairScan
  (corrido con LiteRT) o, si el modelo no está seguro, por el método clásico
  de OpenCV, y estable de un cuadro a otro; el enderezado de una página;
  inglés y español.
- Fotos con el disparador, con las teclas de volumen o solas cuando la
  página se queda quieta; hasta 50 importadas de la galería; el documento
  se conserva al cerrar la app.
- Las esquinas se mueven a mano, con asas en las esquinas y en los lados y
  una lupa; el editor se abre solo si no se halla la página.
- Las proporciones reales de la página, con la distancia focal de la
  cámara; limpieza en color, gris, blanco y negro, para pizarras, o
  ninguna.
- PDF en A4 o carta, con las páginas en blanco y negro comprimidas como un
  fax (CCITT grupo 4); guardado en cualquier carpeta, o compartido como
  PDF o como imágenes.
- El texto reconocido con Tesseract, en inglés, en español y en otros 124
  idiomas que se bajan al elegirlos y se comprueban por su SHA-256, puesto
  en el PDF como una capa invisible.
- El orden de las páginas: una página arrastrada a otro sitio; varias
  elegidas, para borrarlas juntas o llevarlas al principio o al final; el
  documento invertido, ordenado por la fecha de las fotos o con sus
  anversos y reversos intercalados; un borrado o un cambio del orden
  deshecho desde una barra al pie.
- La pantalla de la cámara: el disparador en el centro, entre la
  importación y la última página (con el número de páginas, que abre la
  cuadrícula); con el teléfono apaisado, la imagen cabe y los mandos van a
  los lados.
- La revisión del escaneo: las páginas una a una, que se pasan con el
  dedo, una tira con todas, herramientas para repetir, recortar, girar,
  filtrar y borrar, el nombre del documento (que toma el PDF), y
  «Exportar» en una hoja con las tres salidas; junto a la página con el
  teléfono apaisado.
- «Reiniciar», en la cámara, la revisión y la cuadrícula, empieza de
  cero: un nombre y un diálogo donde «Cancelar el escaneo» y «Documento
  nuevo» hacían lo mismo.
- Iconos en los botones y en los menús de todas las pantallas.
- Una página cambiada varias veces seguidas (girada, con otro filtro) ya
  no se hace de nuevo, ni se lee su texto, por cada cambio.
- Fotos más rápidas: el disparador queda libre en cuanto la cámara entrega
  el JPEG, que se guarda tal cual; la página se busca en una copia
  reducida; fotos de unos 12 megapíxeles. Salir de la cámara mientras se
  toma una foto ya no cierra la app.
- Un escaneo cancelado desde la pantalla de la cámara: se borran sus
  páginas y se detiene la importación en curso, tras una pregunta; se ve
  el avance de la importación.

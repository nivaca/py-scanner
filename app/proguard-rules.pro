# Las reglas de R8 de la app.
# OpenCV llama desde su código nativo a clases de Java por su nombre:
# R8 no debe quitarlas ni cambiarles el nombre.
-keep class org.opencv.** { *; }

# LiteRT llama a estas clases desde su biblioteca nativa
-keep class org.tensorflow.lite.** { *; }

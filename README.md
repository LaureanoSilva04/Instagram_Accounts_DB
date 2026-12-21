# Instagram Accounts DB

Programa de terminal en Java que extrae nombres de usuario de capturas de pantalla
de la lista de seguidores de Instagram mediante OCR, los guarda en archivos de texto
y permite comparar dos snapshots para ver altas y bajas.

## Requisitos

- JDK 17 o superior y Maven.
- Tesseract OCR con datos de idioma inglés (`eng.traineddata`).
  - Linux (Debian/Ubuntu): `sudo apt install tesseract-ocr tesseract-ocr-eng`
  - Windows: instalar Tesseract y poner la ruta a `tessdata` en `config.properties`.

Tess4J incluye los binarios nativos, pero **no** incluye `eng.traineddata` en el JAR.
Si la ruta no se detecta automáticamente, configura `ocr.datapath`.

## Preparación

1. Crea la carpeta `capturas/` y pon dentro las imágenes (`.png`, `.jpg`, `.jpeg`).
2. Revisa `config.properties` si quieres cambiar carpetas, idioma o longitudes.

La carpeta `datos/` se crea automáticamente al guardar.

## Ejecución

```bash
mvn compile exec:java
```

> Usa `compile exec:java`: el goal `exec:java` por sí solo no compila los cambios.

Menú:

1. **Escanear capturas** — OCR de todas las imágenes, muestra los usuarios detectados
   con su confianza. Puedes elegir números, `A` (todos), `N` (ninguno) o `+usuario`
   para añadir uno a mano. Lo aceptado queda como "pendiente".
2. **Guardar en archivo** — escribe un snapshot `datos/cuentas_AAAA-MM-DD_HH-mm-ss.txt`
   y actualiza `datos/cuentas_actual.txt`. Reemplaza el archivo actual.
3. **Comparar archivos** — compara el penúltimo snapshot con el actual, o dos rutas
   indicadas a mano. Muestra nuevas, eliminadas y sin cambios; opcionalmente guarda
   un informe `diff_*.txt`.

## Formato de archivo

Un usuario por línea, en minúsculas, sin `@`, ordenado, UTF-8 y saltos de línea LF:

```
ana
juan_perez
lau.92
```

Las líneas vacías y los comentarios (`# ...`) se ignoran al leer.

## Recorte automático

`config.properties` controla el recorte (`crop.*`):

- `crop.mode=auto` (default): detecta capturas completas de Instagram (portrait, anchas)
  y recorta la columna de la lista (avatar + usuario + nombre). Las imágenes ya recortadas
  se dejan intactas.
- `crop.mode=manual`: aplica siempre los ratios configurados.
- `crop.mode=off`: no recorta.

Los ratios (`crop.left/top/right/bottom`, valores 0..1) definen el área a conservar sobre
la imagen original. Los defaults están pensados para una captura completa de lista de
seguidores en modo oscuro. Si el recorte no encaja en tu dispositivo, activa
`crop.debug=true` para guardar el resultado en `datos/debug/` y ajusta los ratios.

Además del recorte por ratios, el programa hace un ajuste fino usando palabras detectadas
por OCR (cabeceras como *followers/seguidores* y botones como *Message/Seguir*) para
bajar el tope y cortar la columna de botones cuando se detectan.

## Precisión

El OCR puede confundir caracteres (`l`/`I`/`1`, `0`/`O`) o leer texto de la interfaz.
Por eso el paso de revisión manual existe: no guardes sin revisar la lista mostrada.
El preprocesado (escala, gris, contraste y umbral de Otsu) y el filtro por el formato
de usuario de Instagram reducen el ruido, pero no lo eliminan.

Los nombres visibles (display name) a veces cumplen el patrón de usuario y aparecen como
falsos positivos; por ahora se descartan en la revisión manual. Un ajuste futuro es usar
la posición/estructura de la fila para quedarnos solo con el @usuario real.

## Pruebas

```bash
mvn test
```

# Imágenes: método exacto para agregar personajes y categorías

Este archivo es la regla para cualquier persona o Muse (de Jony, de
Néstor o de Erick) que agregue un personaje o una categoría nueva.
Síguela paso a paso, sin saltarte la verificación. Así ninguna imagen
entra con error y el APK siempre nace con todas las imágenes adentro.

## La idea en una frase

Cada imagen va **guardada dentro de la app** como texto base64 en
`app/src/main/assets/categories/<carpeta>/<id>.webp.b64`. Al compilar
y al jugar **no se descarga nada**: no hay direcciones de internet en
los datos y la compilación falla si falta una imagen.

¿Por qué base64 y no el `.webp` directo? Porque el repositorio se
sube como texto (igual que las fuentes en `assets/fonts/*.b64`). La
app decodifica el base64 al mostrar la tarjeta
(`CacheImagenesPersonaje` en `ui/board/Board.kt`).

## Criterio de selección (antes de guardar nada)

Busca la imagen en toda la web y elige meticulosamente. Debe cumplir
todo esto, como la tarjeta de referencia de Wednesday:

1. Es el personaje o plato correcto, reconocible al instante. Si es
   una versión concreta (ejemplo: Vegeta de Dragon Ball Z, Nemo el
   pez de Buscando a Nemo, Burro el de Shrek), debe ser esa versión.
2. Rostro o sujeto claro y grande, en la mitad superior de la
   tarjeta. Nada de cuerpo completo con la cara chiquita.
3. Fondo sencillo que no distraiga.
4. En color, nítida, sin recortes que corten la cabeza, el pelo o el
   sombrero.
5. Sin texto, marcas de agua, logos ni letreros que compitan con el
   personaje (el texto que forma parte del personaje, como la playera
   de Harley Quinn, sí se vale).
6. Si la primera opción no cumple, sigue buscando. No guardes una
   imagen "más o menos": en tarjeta se nota.

## Pasos exactos

### 1. Descargar y preparar la imagen

- Descarga la imagen elegida (la original, no una miniatura).
- Recórtala **cuadrada** centrada en el rostro o sujeto principal,
  sin cortar cabeza ni pelo.
- Déjala en **máximo 480×480**, formato **WebP real, calidad 80**.
  Peso sano: entre 1 KB y 200 KB; lo normal es 10–60 KB.
- Verifica que abre y se ve bien ya recortada, no solo la original.

Ejemplo con Python y Pillow (ajusta la ruta y el recorte):

```python
from PIL import Image
im = Image.open("descargada.jpg").convert("RGB")
# Recorte cuadrado: (izquierda, arriba, derecha, abajo) en píxeles,
# centrado en el rostro/sujeto y sin cortar la cabeza.
im = im.crop((x0, y0, x1, y1)).resize((480, 480))
im.save("nuevo_personaje.webp", "WEBP", quality=80)
```

Si la fuente es más chica que 480, no la escales de más: guárdala a
su tamaño cuadrado real (la app la reduce a ~240 px en pantalla).

### 2. Guardarla dentro de la app en base64

Convierte el `.webp` a texto base64 con saltos de línea cada 76
caracteres y guárdalo con el nombre exacto `<id>.webp.b64` en la
carpeta de su categoría:

```python
import base64, textwrap, pathlib
raw = pathlib.Path("nuevo_personaje.webp").read_bytes()
assert raw[:4] == b"RIFF" and raw[8:12] == b"WEBP", "No es WebP real"
texto = "\n".join(textwrap.wrap(base64.b64encode(raw).decode(), 76)) + "\n"
pathlib.Path(
    "app/src/main/assets/categories/<carpeta>/nuevo_personaje.webp.b64"
).write_text(texto)
```

- `<id>` en minúsculas con guiones bajos, único en todo el juego
  (ejemplo: `spider_man`, `paella`).
- Nunca subas el `.webp` binario: `.gitignore` lo bloquea a propósito.
  Lo que se sube es el `.webp.b64`.

### 3. Registrarlo en characters.json

En `app/src/main/assets/categories/<carpeta>/characters.json` agrega
(o corrige) la entrada, con esta forma exacta y **sin `imageUrl`**:

```json
{
  "id": "nuevo_personaje",
  "name": "Nombre Visible",
  "imagePath": "categories/<carpeta>/nuevo_personaje.webp.b64",
  "category": "<id-de-la-categoria>",
  "focalX": 0.5,
  "focalY": 0.5
}
```

- `imagePath` siempre es `categories/<carpeta>/<id>.webp.b64`.
- `focalX`/`focalY` entre 0 y 1: el punto que la tarjeta prioriza al
  recortar. Con la imagen ya cuadrada y centrada, 0.5 y 0.5.
- Cada categoría tiene **20 personajes** (el tablero es 4×5; en el
  tema SansTill se ve en 5 columnas, pero siguen siendo 20).

### 4. Si es una categoría nueva

1. Crea la carpeta `app/src/main/assets/categories/<carpeta>/` con su
   `characters.json` de 20 personajes y sus 20 `.webp.b64`.
2. Regístrala en `app/src/main/assets/categories/categories.json`
   con `id`, `name` visible y `folder` = `<carpeta>`.
3. No dejes carpetas sin registrar ni registradas sin carpeta: la
   prueba automática lo detecta.

### 5. Verificar antes de subir (obligatorio)

1. **Hoja de contacto:** arma una cuadrícula 5×4 con las 20 tarjetas
   de la categoría y el nombre bajo cada una, y mírala completa.
   Ninguna vacía, rota, equivocada, borrosa o ilegible. Si una se ve
   mal, vuelve al paso 1 con esa.
2. **Compilación y pruebas:**

   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

   - La tarea `verificarImagenesEmbebidas` corre sola antes de
     compilar y **falla** si falta una imagen, si el base64 está
     corrupto o si no es WebP real.
   - `CategoriesDataTest` exige 20 por categoría, rutas exactas, las
     imágenes dentro de la app y que no sobren ni falten archivos.
3. Solo con eso en verde se sube, junto con el resto del paquete
   aprobado. Nunca dependas de una dirección de internet para que la
   imagen aparezca: si la URL muere mañana, la app ni se entera
   porque la imagen ya va adentro.

### 6. Registrar la fuente

Anota en `FUENTES.md` de dónde salió cada imagen nueva (dirección y
qué es). Es solo registro para los tres; la app no usa esas
direcciones.

## Errores que ya pasaron (no repetir)

- **Paella (3.1):** su dirección de internet dejó de responder al
  compilar y la tarjeta salió sin imagen. Por eso ahora todo va
  guardado dentro.
- **Pollo frito:** la dirección guardada no era la imagen aprobada.
  Por eso se revisa la hoja de contacto final, no la lista de
  direcciones.
- **Descarga silenciosa:** antes, si una imagen no bajaba, la
  compilación seguía verde y el APK salía incompleto. Ahora la
  verificación hace fallar la compilación.

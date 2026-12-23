# Adivina Quién

Juego de deducción para Android: cada jugador recibe un personaje secreto
elegido por otro jugador y tiene que adivinar quién es haciendo preguntas
y descartando personajes de su tablero.

## Modos de juego

- **En este teléfono**: de 2 a 6 jugadores, los demás son simulados.
- **WiFi local**: de 2 a 6 teléfonos en la misma red WiFi. Un jugador crea
  la sala como anfitrión y los demás la encuentran automáticamente, sin
  escribir direcciones IP. Todos los teléfonos deben tener la misma
  versión de la aplicación.
- **Online** (broker con código de sala): en la pestaña Online de la
  pantalla principal, para jugar desde redes distintas, sin VPN. El
  anfitrión crea la sala y su pantalla muestra un código (por ejemplo
  LH-4821); los demás entran escribiendo ese código. Los mensajes pasan
  por un servidor chiquito en Cloudflare (carpeta `broker/`, ver su
  README para desplegarlo) que solo los reenvía, sin guardar partidas.
  La sala puede llevar contraseña opcional: si el anfitrión pone una,
  quien entre debe escribirla.

Categorías actuales (14, con 20 opciones por categoría): celebridades,
personajes de comics, personajes de anime, películas, series, personajes
de película, personajes de series, comida, personajes animados, marcas,
animales, historia, videojuegos y personajes de videojuegos.

## Tecnología

- Kotlin con Jetpack Compose (Material 3), tema oscuro.
- Multijugador local: descubrimiento de salas con NSD/mDNS y mensajes
  JSON por TCP entre el anfitrión y los clientes.
- Los personajes viven en `app/src/main/assets/categories/` como archivos
  JSON y sus imágenes van guardadas dentro de la app como texto base64
  (`.webp.b64`), igual que las fuentes. Al compilar y al jugar no se
  descarga nada; si falta una imagen, la compilación falla. El método
  exacto para agregar personajes o categorías está en `IMAGENES.md`
  (léelo antes de tocar imágenes) y la procedencia de cada imagen en
  `FUENTES.md`.
- `minSdk` 24, `targetSdk` 34, Java 17.

## Compilar

Con Android Studio, o desde la terminal:

```bash
./gradlew testDebugUnitTest assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

La firma con la clave privada solo se usa cuando la clave y sus
contraseñas están presentes en los secretos de GitHub; en compilaciones
locales se usa la firma temporal de prueba. La clave privada nunca se
sube al repositorio (está cubierta por `.gitignore`).

## Publicación automática

El workflow `.github/workflows/compilar-apk.yml`:

- En cada **pull request** compila la app y corre las pruebas unitarias,
  para revisar el cambio antes de aceptarlo.
- Al subir a **`main`** (o al lanzarlo a mano) además publica el APK en
  la release de prueba `apk-de-prueba` para descarga directa.

## Cómo colaborar

1. Crea una rama desde `main` con un nombre claro, por ejemplo
   `tu-usuario/descripcion-corta`.
2. Haz cambios chicos y enfocados; evita mezclar temas distintos en un
   mismo pull request.
3. Abre un pull request hacia `main` explicando qué cambia y cómo se
   probó. No subas cambios directos a `main`.
4. Espera a que la compilación automática pase y a que otro colaborador
   revise antes de fusionar.

### Al publicar una versión nueva

Sube `versionCode` y `versionName` en `app/build.gradle.kts`.
`PROTOCOL_VERSION` en
`app/src/main/java/com/jugador/adivinaquien/network/protocol/Protocol.kt`
solo se sube cuando cambia el protocolo de red (mensajes entre
teléfonos): es la constante que los teléfonos comparan al entrar a una
sala. Cambios locales como temas o imágenes no la tocan, para poder
seguir jugando contra teléfonos con la versión anterior (desde la 3.0
va en 28).


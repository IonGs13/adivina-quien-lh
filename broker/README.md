# Broker de Adivina Quién LH

## Qué es

Es el servidor chiquito que pasa los mensajes entre los teléfonos cuando
juegan por internet, cada quien desde su casa.

- Solo pasa mensajes de un teléfono a otro. No entiende el juego.
- No guarda partidas ni datos. Si el host se sale, la sala se cierra.
- Cada sala es un Durable Object de Cloudflare, identificado por su
  código, por ejemplo `LH-4821`.
- Entra en el plan gratis de Cloudflare.

La app se conecta así:

```text
wss://adivina-quien-broker.<cuenta>.workers.dev/room/LH-4821?role=host
wss://adivina-quien-broker.<cuenta>.workers.dev/room/LH-4821?role=guest
```

## Antes de empezar

1. Crear una cuenta gratis en [cloudflare.com](https://www.cloudflare.com).
2. Confirmar el correo.
3. La primera vez, Cloudflare pide elegir el nombre de tu subdominio
   `workers.dev`. Ese nombre es el `<cuenta>` de la dirección final.

No hay que pegar ningún token ni contraseña en estos archivos ni en el
repo. El acceso lo maneja Cloudflare al iniciar sesión.

## Desplegar desde una compu

Se necesita [Node.js](https://nodejs.org). Dentro de esta carpeta
(`broker/`), correr:

```bash
npx wrangler login
npx wrangler deploy
```

- `wrangler login` abre el navegador para entrar a tu cuenta de
  Cloudflare. Solo se hace la primera vez en esa compu.
- `wrangler deploy` sube el broker. Al terminar, muestra la dirección.

Para actualizar el broker después de un cambio, se corre otra vez
`npx wrangler deploy` en esta misma carpeta. La dirección no cambia.

## Desplegar desde el teléfono

Si esta carpeta ya está en el repo de GitHub, se puede conectar el repo
desde el navegador del teléfono:

1. Entrar a [dash.cloudflare.com](https://dash.cloudflare.com) con tu
   cuenta.
2. Ir a **Workers & Pages** → **Create** → importar/conectar el
   repositorio de GitHub y elegir el repo del juego.
3. En la configuración de compilación:
   - **Root directory** (carpeta raíz): `broker`
   - **Deploy command** (comando de despliegue): `npx wrangler deploy`
4. Guardar y desplegar. Cada vez que se suba un cambio a la rama
   elegida, Cloudflare vuelve a desplegar solo.

Los nombres exactos de los botones pueden variar un poco según la
versión del panel de Cloudflare.

## Qué dirección queda

Al desplegar, el broker queda en una dirección como esta:

```text
https://adivina-quien-broker.<cuenta>.workers.dev
```

Para probar que vive, abrir en el navegador:

```text
https://adivina-quien-broker.<cuenta>.workers.dev/health
```

Debe responder solo `ok`.

## Conectar la app

En la app se cambia **una sola constante**, `BROKER_URL`, en
`network/Broker.kt`, a la misma dirección pero con `wss://` en vez de
`https://`, sin nada al final:

```kotlin
const val BROKER_URL = "wss://adivina-quien-broker.<cuenta>.workers.dev"
```

La app sola le agrega `/room/<código>?role=host` o `?role=guest` según
quién crea la sala y quién entra.

## Cómo se comporta

- Solo puede haber un host por sala. Si el código ya está en uso, el
  segundo host recibe el error `code_taken`.
- Si un guest entra con un código que no existe, recibe
  `room_not_found`.
- Cuando un guest entra o se sale, el host recibe `peer_joined` o
  `peer_left`.
- El host puede desconectar a un guest mandando
  `{"broker":"kick","to":"<id-guest>"}`; al host le llega el
  `peer_left` de ese guest.
- Si el host se desconecta, a cada guest le llega `host_left` y su
  conexión se cierra.
- Los mensajes de más de 64 KB cierran esa conexión.

Ojo simple: el código tiene solo 4 dígitos, así que es para jugar entre
conocidos. No mandar datos sensibles por el juego.

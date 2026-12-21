// Broker de Adivina Quién LH.
//
// Solo pasa mensajes entre los teléfonos de una sala. No guarda partidas,
// no interpreta los mensajes del juego y no usa base de datos: todo vive
// en las conexiones WebSocket abiertas de cada sala.
//
// Una sala = un Durable Object (SalaBroker). El código de sala (LH-4821)
// decide a qué objeto llega cada conexión.

const MAX_MESSAGE_BYTES = 64 * 1024; // 64 KB por mensaje.
const ROOM_CODE_PATTERN = /^LH-\d{4}$/;

function sendJson(socket, value) {
  try {
    socket.send(JSON.stringify(value));
    return true;
  } catch {
    return false;
  }
}

function closeQuietly(socket, code, reason) {
  try {
    socket.close(code, reason);
  } catch {
    // La conexión ya estaba cerrada; no hay nada que hacer.
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    // Prueba de vida: abrir esta dirección en el navegador debe decir "ok".
    if (url.pathname === "/" || url.pathname === "/health") {
      return new Response("ok", {
        headers: { "content-type": "text/plain; charset=utf-8" },
      });
    }

    // Única ruta de juego: /room/LH-4821?role=host  o  ?role=guest
    const match = url.pathname.match(/^\/room\/([^/]+)$/);
    if (!match) {
      return new Response("No encontrado", { status: 404 });
    }

    const roomCode = decodeURIComponent(match[1]);
    if (!ROOM_CODE_PATTERN.test(roomCode)) {
      return new Response("Código de sala inválido", { status: 400 });
    }

    const role = url.searchParams.get("role");
    if (role !== "host" && role !== "guest") {
      return new Response("Rol inválido", { status: 400 });
    }

    if (request.headers.get("Upgrade")?.toLowerCase() !== "websocket") {
      return new Response("Se esperaba una conexión WebSocket", {
        status: 426,
      });
    }

    // El mismo código siempre cae en el mismo Durable Object (la sala).
    const id = env.ROOMS.idFromName(roomCode);
    const room = env.ROOMS.get(id);
    return room.fetch(request);
  },
};

export class SalaBroker {
  constructor(ctx, env) {
    this.ctx = ctx;
    this.env = env;
    // Ids cuya salida ya se avisó, para no avisar dos veces si llegan
    // un error y un cierre de la misma conexión.
    this.departed = new Set();
  }

  // Conexiones vivas con su identidad { id, role } guardada en el socket.
  // getWebSockets() también devuelve las que están hibernando.
  peers() {
    const result = [];
    for (const socket of this.ctx.getWebSockets()) {
      if (socket.readyState !== WebSocket.OPEN) continue;
      const attachment = socket.deserializeAttachment();
      if (attachment && attachment.id && attachment.role) {
        result.push({ socket, id: attachment.id, role: attachment.role });
      }
    }
    return result;
  }

  hostPeer() {
    return this.peers().find((peer) => peer.role === "host") ?? null;
  }

  async fetch(request) {
    const url = new URL(request.url);
    const role = url.searchParams.get("role");

    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);

    const host = this.hostPeer();

    // Un solo host por sala.
    if (role === "host" && host) {
      this.ctx.acceptWebSocket(server);
      sendJson(server, {
        broker: "error",
        code: "code_taken",
        text: "Ese código ya está en uso.",
      });
      closeQuietly(server, 1008, "code_taken");
      return new Response(null, { status: 101, webSocket: client });
    }

    // Un guest solo entra si la sala ya tiene host.
    if (role === "guest" && !host) {
      this.ctx.acceptWebSocket(server);
      sendJson(server, {
        broker: "error",
        code: "room_not_found",
        text: "No existe una sala con ese código. Revisa el código.",
      });
      closeQuietly(server, 1008, "room_not_found");
      return new Response(null, { status: 101, webSocket: client });
    }

    const id = crypto.randomUUID();

    // Hibernación: Cloudflare puede dormir la sala sin tumbar las
    // conexiones. La identidad viaja pegada al socket (attachment),
    // así sigue disponible cuando la sala despierte.
    this.ctx.acceptWebSocket(server);
    server.serializeAttachment({ id, role });

    sendJson(server, { broker: "welcome", id, role });

    if (role === "guest" && host) {
      sendJson(host.socket, { broker: "peer_joined", id });
    }

    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage(socket, message) {
    const attachment = socket.deserializeAttachment();
    if (!attachment || !attachment.id || !attachment.role) return;

    // Límite de tamaño: si se pasa, se cierra esa conexión.
    const size =
      typeof message === "string"
        ? new TextEncoder().encode(message).byteLength
        : message.byteLength;
    if (size > MAX_MESSAGE_BYTES) {
      closeQuietly(socket, 1009, "message_too_big");
      return;
    }

    // El juego habla en texto JSON; cualquier otra cosa se ignora.
    if (typeof message !== "string") return;

    let parsed;
    try {
      parsed = JSON.parse(message);
    } catch {
      return; // JSON inválido: se ignora en silencio.
    }

    if (!parsed || typeof parsed !== "object") return;

    // Orden del broker, no mensaje de juego: el host puede desconectar
    // a un guest con {"broker":"kick","to":"<id-guest>"}.
    // Un guest no puede kickear a nadie; si lo intenta, se ignora.
    if (parsed.broker === "kick") {
      if (attachment.role !== "host" || typeof parsed.to !== "string") {
        return;
      }
      const target = this.peers().find(
        (peer) => peer.role === "guest" && peer.id === parsed.to,
      );
      if (!target) return; // Ese guest ya no está: se ignora en silencio.
      closeQuietly(target.socket, 1000, "kicked");
      // Avisa al host peer_left como si el guest se hubiera desconectado.
      // Si el cierre también dispara webSocketClose, el aviso no se repite.
      this.handleDeparture(target.socket);
      return;
    }
    if (parsed.broker !== undefined) return;

    if (typeof parsed.to !== "string" || typeof parsed.data !== "string") {
      return;
    }

    const peers = this.peers();
    let target = null;

    if (attachment.role === "guest") {
      // Un guest solo puede mandar al host.
      if (parsed.to !== "host") return;
      target = peers.find((peer) => peer.role === "host") ?? null;
    } else {
      // El host manda a un guest concreto, por su id.
      target =
        peers.find(
          (peer) => peer.role === "guest" && peer.id === parsed.to,
        ) ?? null;
    }

    // Destino que no existe: se ignora en silencio.
    if (!target) return;

    // data pasa tal cual, sin interpretarla.
    sendJson(target.socket, { from: attachment.id, data: parsed.data });
  }

  async webSocketClose(socket) {
    this.handleDeparture(socket);
  }

  async webSocketError(socket) {
    // Al cerrar, webSocketClose hace el aviso de salida una sola vez.
    closeQuietly(socket, 1011, "error");
  }

  handleDeparture(socket) {
    const attachment = socket.deserializeAttachment();
    // Conexiones rechazadas (code_taken / room_not_found) no tienen
    // identidad: su cierre no avisa nada.
    if (!attachment || !attachment.id || !attachment.role) return;
    if (this.departed.has(attachment.id)) return;
    this.departed.add(attachment.id);

    const peers = this.peers().filter((peer) => peer.id !== attachment.id);

    if (attachment.role === "guest") {
      const host = peers.find((peer) => peer.role === "host");
      if (host) {
        sendJson(host.socket, { broker: "peer_left", id: attachment.id });
      }
      return;
    }

    // Se fue el host: la sala se cierra para todos.
    for (const peer of peers) {
      if (peer.role !== "guest") continue;
      sendJson(peer.socket, { broker: "host_left" });
      closeQuietly(peer.socket, 1000, "host_left");
    }
  }
}

package com.herreria.presupuestos.dto;

/** Lo único que el navegador manda por el chat: el texto. El autor lo decide el servidor, nunca el cliente. */
public record EnviarMensaje(String texto) {
}

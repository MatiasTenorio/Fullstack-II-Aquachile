package com.duoc.aquachile_backend.ofertas;

import jakarta.validation.constraints.NotNull;

/** true publica la oferta en el portal; false la retira. */
public record PublicacionRequest(@NotNull(message = "Indica si la oferta se publica") Boolean publicada) {
}

package com.duoc.aquachile_backend.ia;

/** Si la IA esta disponible en el servidor, con que modelo y cuanto del limite diario se ha usado. */
public record EstadoIaResponse(boolean disponible, String proveedor, String modelo, UsoIaResponse uso) {
}

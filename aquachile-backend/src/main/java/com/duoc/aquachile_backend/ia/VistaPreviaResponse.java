package com.duoc.aquachile_backend.ia;

/** Lo que exactamente se enviaria a la IA, para que la persona lo revise antes de confirmar. */
public record VistaPreviaResponse(String textoEnviado, int datosOcultados, boolean recortado, String proveedor, String modelo) {
}

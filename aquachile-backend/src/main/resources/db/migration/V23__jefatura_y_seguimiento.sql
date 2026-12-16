-- Vuelve el rol Jefatura, ahora de solo consulta (panel de gestion), y datos para el seguimiento:
-- resultado general de la evaluacion y fecha de cierre de la solicitud (para medir plazos).
ALTER TABLE usuarios DROP CONSTRAINT chk_usuarios_rol;
ALTER TABLE usuarios ADD CONSTRAINT chk_usuarios_rol CHECK (rol IN (
    'ANALISTA_RECLUTAMIENTO',
    'PROFESIONAL_EVALUADOR',
    'ADMINISTRADOR',
    'JEFATURA'
));

-- Cuenta de demostracion (clave de prueba igual a las demas cuentas de la demo)
INSERT INTO usuarios (nombre, email, password_hash, rol, activo)
SELECT 'Jefatura Gestión', 'jefatura@aquachile.cl',
       '$2a$10$WTXkCqcIl0ELRsz7O0FcRuKxfpLOrbnq7SHsfDDis89gJDPW7tsyq', 'JEFATURA', TRUE
WHERE NOT EXISTS (SELECT 1 FROM usuarios WHERE email = 'jefatura@aquachile.cl');

ALTER TABLE solicitudes ADD COLUMN resultado_general VARCHAR(40);
ALTER TABLE solicitudes ADD COLUMN cerrada_en TIMESTAMPTZ;

-- Las solicitudes ya cerradas toman como fecha de cierre la ultima de su bitacora
UPDATE solicitudes s
SET cerrada_en = (SELECT max(h.fecha) FROM historial_estados h WHERE h.solicitud_id = s.id)
WHERE s.estado IN ('FINALIZADO', 'CANCELADO');

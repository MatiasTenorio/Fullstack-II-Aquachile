-- Elimina la cuenta de prueba "Jefatura Prueba" (jefatura@aquachile.test).
-- El rol Jefatura se elimino en V9 y la cuenta quedo desactivada sin uso.
-- Primero se borran sus datos temporales (codigos OTP y conexion con Google Calendar). Si la cuenta
-- aparece en datos que deben conservarse (historial, acciones, solicitudes u ofertas), no se borra
-- y solo se deja un aviso en el log, para no perder trazabilidad.
DO $$
DECLARE
    v_id BIGINT;
BEGIN
    SELECT id INTO v_id FROM usuarios WHERE email = 'jefatura@aquachile.test';
    IF v_id IS NULL THEN
        RETURN;
    END IF;
    BEGIN
        DELETE FROM codigos_otp WHERE usuario_id = v_id OR usuario_objetivo_id = v_id;
        DELETE FROM google_conexiones WHERE usuario_id = v_id;
        DELETE FROM usuarios WHERE id = v_id;
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'La cuenta jefatura@aquachile.test tiene datos asociados y se mantiene desactivada';
    END;
END $$;

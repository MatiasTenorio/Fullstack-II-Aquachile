-- El acceso interno queda limitado al dominio corporativo @aquachile.cl (simulado en el prototipo).
-- Las cuentas de prueba @aquachile.test pasan a @aquachile.cl. Si ya existe una cuenta con el
-- correo nuevo, la antigua se deja como esta.
UPDATE usuarios u
SET email = replace(u.email, '@aquachile.test', '@aquachile.cl')
WHERE u.email LIKE '%@aquachile.test'
  AND NOT EXISTS (SELECT 1 FROM usuarios o WHERE o.email = replace(u.email, '@aquachile.test', '@aquachile.cl'));

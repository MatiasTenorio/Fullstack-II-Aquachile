-- Ofertas ficticias y verosimiles para la demostracion del portal (datos de ejemplo, no son vacantes reales).
-- Solo se agregan si no existe ya una oferta con el mismo cargo y ubicacion.
INSERT INTO ofertas (cargo, familia_cargo, ubicacion, modalidad, cupos, descripcion, funciones, requisitos, beneficios,
                     sueldo_min, sueldo_max, estado, fecha_publicacion, fecha_cierre, creada_en, actualizada_en)
SELECT o.cargo, o.familia, o.ubicacion, o.modalidad, o.cupos, o.descripcion, o.funciones, o.requisitos, o.beneficios,
       o.sueldo_min, o.sueldo_max, 'PUBLICADA', now() - o.antiguedad, CURRENT_DATE + o.dias_cierre, now() - o.antiguedad, now()
FROM (VALUES
    ('Analista de Sistemas', 'Profesional B C', 'Puerto Montt, Los Lagos', 'HIBRIDA', 1,
     'Buscamos un Analista de Sistemas para apoyar la operación y mejora de las aplicaciones internas de producción y administración. Trabajará con usuarios de planta y oficinas, levantando requerimientos y coordinando soluciones con proveedores tecnológicos.',
     E'Levantar y documentar requerimientos de las áreas usuarias\nAdministrar y dar soporte a las aplicaciones de producción\nCoordinar desarrollos y pruebas con proveedores externos\nElaborar reportes e indicadores con herramientas de análisis de datos\nCapacitar a usuarios en el uso de los sistemas',
     E'Título de Ingeniería en Informática, Ingeniería Civil Informática o carrera afín\nAl menos 2 años de experiencia como analista de sistemas o soporte de aplicaciones\nConocimientos de SQL y modelamiento de procesos\nManejo de herramientas de análisis de datos (deseable Power BI)\nDisponibilidad para visitar plantas de la región',
     E'Modalidad híbrida (3 días presenciales)\nSeguro complementario de salud y vida\nBono anual por cumplimiento de metas\nCapacitación y certificaciones\nAguinaldos de Fiestas Patrias y Navidad',
     1400000, 1700000, INTERVAL '6 days', 25),
    ('Monitor Producción', 'Técnico B C', 'Quellón, Los Lagos', 'PRESENCIAL', 3,
     'Buscamos Monitores de Producción para nuestra planta de proceso en Quellón. Serán responsables de controlar los estándares de calidad e inocuidad en las líneas de proceso, apoyando al supervisor en la coordinación del turno.',
     E'Controlar parámetros de calidad e inocuidad en las líneas de proceso\nRegistrar controles y desviaciones en los formularios del turno\nApoyar al supervisor en la coordinación del personal\nVerificar el cumplimiento de las normas de higiene y seguridad\nInformar oportunamente incidentes y no conformidades',
     E'Título técnico en Alimentos, Acuicultura o carrera afín\nAl menos 1 año de experiencia en plantas de proceso de alimentos\nConocimiento de normas HACCP y BPM\nDisponibilidad para turnos rotativos\nResidencia en Quellón o alrededores (deseable)',
     E'Contrato indefinido después del período de prueba\nTransporte de acercamiento\nCasino en la planta\nBono de producción\nSeguro complementario de salud',
     850000, 980000, INTERVAL '3 days', 20),
    ('Tecnico Mantencion Senior', 'Técnico A', 'Calbuco, Los Lagos', 'PRESENCIAL', 1,
     'Buscamos un Técnico de Mantención Senior para liderar la mantención preventiva y correctiva de los equipos de la piscicultura, asegurando la continuidad de los sistemas de recirculación, bombeo y oxigenación.',
     E'Planificar y ejecutar la mantención preventiva de equipos críticos\nDiagnosticar y resolver fallas eléctricas y mecánicas\nCoordinar trabajos con contratistas y bodega de repuestos\nRegistrar las intervenciones en el sistema de mantención\nGuiar técnicamente al equipo de mantención',
     E'Título técnico en Electricidad, Electromecánica o Mantenimiento Industrial\nAl menos 4 años de experiencia en mantención industrial\nConocimientos de sistemas de bombeo, tableros eléctricos y PLC\nLicencia SEC (deseable)\nDisponibilidad para turnos de llamado',
     E'Contrato indefinido\nBono por turno de llamado\nTransporte de acercamiento desde Puerto Montt\nCasino en las instalaciones\nCapacitación técnica continua',
     1200000, 1450000, INTERVAL '10 days', 30),
    ('Jefe de SSO', 'Jefatura', 'Castro, Los Lagos', 'PRESENCIAL', 1,
     'Buscamos un Jefe de Seguridad y Salud Ocupacional para liderar la gestión preventiva de nuestras operaciones en Chiloé, asegurando el cumplimiento normativo y una cultura de seguridad en todos los equipos.',
     E'Diseñar y liderar el programa de seguridad y salud ocupacional\nAsegurar el cumplimiento de la normativa legal vigente\nInvestigar accidentes y definir planes de acción\nCoordinar con el comité paritario y la mutualidad\nReportar indicadores de accidentabilidad a la gerencia',
     E'Título de Ingeniería en Prevención de Riesgos\nRegistro vigente en la SEREMI de Salud\nAl menos 5 años de experiencia, 2 de ellos en jefaturas\nConocimiento de ISO 45001\nDisponibilidad para visitar centros y plantas',
     E'Contrato indefinido\nVehículo de la empresa para traslados\nBono anual por cumplimiento de metas\nSeguro complementario de salud y vida\nPrograma de desarrollo de liderazgo',
     2200000, 2600000, INTERVAL '1 day', 15)
) AS o(cargo, familia, ubicacion, modalidad, cupos, descripcion, funciones, requisitos, beneficios,
       sueldo_min, sueldo_max, antiguedad, dias_cierre)
WHERE NOT EXISTS (SELECT 1 FROM ofertas x WHERE x.cargo = o.cargo AND x.ubicacion = o.ubicacion);

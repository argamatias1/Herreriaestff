-- Datos de EJEMPLO (carpeta db/dev). Se cargan en el perfil dev y, si se pide, en producción (modo demo):
-- SPRING_FLYWAY_LOCATIONS=classpath:db/migration,classpath:db/dev. Por defecto, prod arranca vacía.
-- SQL estándar: corre igual en H2 (dev) y en PostgreSQL.
-- Se insertan sin ids fijos y las relaciones se resuelven por nombre, para no desfasar las secuencias.

INSERT INTO herreria (id, nombre, telefono_whatsapp, zona_trabajo, dias_validez_presupuesto, condiciones_pago)
VALUES (1, 'Herrería Don Ramón', '5491155550000', 'Zona Oeste y CABA', 15,
        '50% de seña para comenzar y el saldo contra entrega. Efectivo o transferencia.');

INSERT INTO configuracion_general (id, margen_ganancia_pct, redondeo) VALUES (1, 20, 100);

INSERT INTO material (nombre, unidad_compra, contenido_unidad_compra, precio, fecha_actualizacion) VALUES
 ('Caño 20x20',          'BARRA',   6,    9500.00,  CURRENT_TIMESTAMP),
 ('Caño 40x40',          'BARRA',   6,   21000.00,  CURRENT_TIMESTAMP),
 ('Planchuela 1 1/4',    'BARRA',   6,    8200.00,  CURRENT_TIMESTAMP - INTERVAL '40' DAY),
 ('Hierro redondo 10 mm','BARRA',   12,  14500.00,  CURRENT_TIMESTAMP - INTERVAL '45' DAY),
 ('Chapa N.º 18',        'PLANCHA', 2.88, 52000.00, CURRENT_TIMESTAMP);

INSERT INTO terminacion (nombre, tipo_precio, valor, activa) VALUES
 ('Antióxido',          'POR_M2',     2500.00, TRUE),
 ('Pintura sintética',  'POR_M2',     6000.00, TRUE),
 ('Galvanizado',        'PORCENTAJE', 25.00,   TRUE),
 ('Pintura epoxi',      'PORCENTAJE', 18.00,   TRUE);

INSERT INTO producto (nombre, categoria, descripcion, activo, orden, modo_calculo, unidad_medida, precio_unitario, mano_obra_unitaria, medida_minima, cargo_fijo) VALUES
 ('Portón corredizo', 'Portones', 'Portón corredizo con riel y ruedas, a medida.', TRUE, 1, 'SIMPLE', 'M2', 185000.00, NULL, 4, 120000.00),
 ('Reja de ventana',  'Rejas',    'Reja de caño y planchuela para ventanas.',      TRUE, 2, 'MATERIALES', 'M2', NULL, 38000.00, 0.5, 0),
 ('Escalera caracol', 'Escaleras','Escalera caracol con escalones de chapa.',      TRUE, 3, 'SIMPLE', 'ESCALON', 95000.00, NULL, 6, 80000.00),
 ('Baranda de balcón','Barandas', 'Baranda de caño con parantes cada 12 cm.',      TRUE, 4, 'MATERIALES', 'METRO_LINEAL', NULL, 30000.00, 1, 0),
 ('Pérgola',          'Estructuras','Pérgola de caño estructural (inactiva, de ejemplo).', FALSE, 5, 'SIMPLE', 'M2', 140000.00, NULL, 6, 0);

INSERT INTO producto_material (producto_id, material_id, cantidad)
SELECT p.id, m.id, x.cant FROM (
  SELECT 'Reja de ventana' AS pn, 'Caño 20x20' AS mn, 3.5 AS cant UNION ALL
  SELECT 'Reja de ventana', 'Planchuela 1 1/4', 2 UNION ALL
  SELECT 'Baranda de balcón', 'Caño 40x40', 2 UNION ALL
  SELECT 'Baranda de balcón', 'Caño 20x20', 5
) x JOIN producto p ON p.nombre = x.pn JOIN material m ON m.nombre = x.mn;

-- Todas las terminaciones para todos los productos
INSERT INTO producto_terminacion (producto_id, terminacion_id)
SELECT p.id, t.id FROM producto p CROSS JOIN terminacion t;

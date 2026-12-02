-- Chat: monto del presupuesto enviado (tarjeta de presupuesto) y marca de "tiene foto"
-- (así el historial se lee sin traer los bytes de las imágenes).
ALTER TABLE mensaje ADD COLUMN monto NUMERIC(12,2);
ALTER TABLE mensaje ADD COLUMN tiene_foto BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_mensaje_no_leidos ON mensaje(autor, leido);

-- La herrería de ejemplo trabaja en todo el país. Es una migración NUEVA (no se edita la V100, que ya se
-- aplicó en las bases existentes: Flyway rechazaría un archivo modificado). Solo toca el dato de ejemplo.
UPDATE herreria SET zona_trabajo = 'toda la Argentina' WHERE id = 1 AND zona_trabajo = 'Zona Oeste y CABA';

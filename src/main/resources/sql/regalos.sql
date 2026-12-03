-- Regalo del grupo 1 (creado por John). No hace falta vaciar la tabla: el TRUNCATE ... CASCADE de usuarios.sql
-- también vacía regalo, porque apunta a grupo
INSERT INTO regalo (grupo_id, url, nombre, tienda, precio_actual, moneda, fecha_ultima_actualizacion)
VALUES (1, 'https://www.amazon.es/dp/B0EXAMPLE', 'Auriculares inalámbricos', 'Amazon', 89.99, 'EUR', now());


-- Historial de precios del regalo 1: el último coincide con precio_actual
INSERT INTO historial_precio (regalo_id, precio, fecha)
VALUES (1, 109.99, now() - interval '20 days'),
       (1, 99.99, now() - interval '10 days'),
       (1, 89.99, now());

-- Alerta de precio de Jane (2) en el regalo 1: avisar cuando baje de 75 €. John (1) no tiene ninguna
INSERT INTO alerta_precio (regalo_id, usuario_id, precio_umbral, activa, fecha_creacion)
VALUES (1, 2, 75.00, true, now());

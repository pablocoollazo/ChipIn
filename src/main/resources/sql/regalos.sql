-- Regalo del grupo 1 (creado por John). No hace falta vaciar la tabla: el TRUNCATE ... CASCADE de usuarios.sql
-- también vacía regalo, porque apunta a grupo
INSERT INTO regalo (grupo_id, url, nombre, tienda, precio_actual, moneda, fecha_ultima_actualizacion)
VALUES (1, 'https://www.amazon.es/dp/B0EXAMPLE', 'Auriculares inalámbricos', 'Amazon', 89.99, 'EUR', now());

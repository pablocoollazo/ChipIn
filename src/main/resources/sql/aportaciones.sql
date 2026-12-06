-- Aportaciones del grupo 1, una en cada estado. No hace falta vaciar la tabla: el TRUNCATE ... CASCADE de
-- usuarios.sql también vacía aportacion, porque apunta a usuario y a grupo.
-- Todas son de John (creador): Jane y Alice no tienen ninguna, porque los tests y usuarios.http las sacan del grupo
-- o las borran, y una aportación lo impediría (409). Total recaudado del grupo 1 = 30.00 (solo cuenta la CONFIRMADA)
INSERT INTO aportacion (grupo_id, usuario_id, importe, metodo, estado, comentario, clave_idempotencia,
                        fecha_creacion, fecha_marcado_pagado, fecha_confirmacion)
VALUES (1, 1, 30.00, 'MANUAL', 'CONFIRMADA', 'Primera parte', 'seed-1',
        now() - interval '5 days', now() - interval '4 days', now() - interval '3 days'),
       (1, 1, 15.00, 'MANUAL', 'MARCADA_PAGADA', 'Bizum enviado', 'seed-2',
        now() - interval '2 days', now() - interval '1 day', null),
       (1, 1, 10.00, 'MANUAL', 'PENDIENTE', null, 'seed-3',
        now() - interval '1 day', null, null),
       (1, 1, 5.00, 'MANUAL', 'RECHAZADA', 'Transferencia equivocada', 'seed-4',
        now() - interval '6 days', now() - interval '6 days', null);

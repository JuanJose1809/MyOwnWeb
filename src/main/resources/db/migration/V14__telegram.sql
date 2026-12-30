-- El bot también atiende por Telegram (docs/specs/telegram.md). Las tablas
-- conservan su nombre: whatsapp_id guarda el identificador de la persona en su
-- canal. Una cuenta puede tener una conexión por canal.
ALTER TABLE whatsapp_conexiones
    ADD COLUMN canal varchar(20) NOT NULL DEFAULT 'WHATSAPP',
    DROP CONSTRAINT uk_whatsapp_conexion_usuario,
    DROP CONSTRAINT uk_whatsapp_conexion_whatsapp,
    ADD CONSTRAINT uk_bot_conexion_usuario UNIQUE (usuario_id, canal),
    ADD CONSTRAINT uk_bot_conexion_persona UNIQUE (whatsapp_id, canal);

ALTER TABLE whatsapp_codigos
    ADD COLUMN canal varchar(20) NOT NULL DEFAULT 'WHATSAPP',
    DROP CONSTRAINT uk_whatsapp_codigo_usuario,
    ADD CONSTRAINT uk_bot_codigo_usuario UNIQUE (usuario_id, canal);

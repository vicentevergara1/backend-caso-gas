-- Perfil de usuario, código/stock crítico de productos, dinero decimal,
-- estados de pedido y mensajes de contacto.

ALTER TABLE usuario
    ADD COLUMN run VARCHAR(9) NULL AFTER id,
    ADD COLUMN first_name VARCHAR(50) NULL AFTER name,
    ADD COLUMN last_name VARCHAR(100) NULL AFTER first_name,
    ADD COLUMN birth_date DATE NULL AFTER password_hash,
    ADD COLUMN region VARCHAR(100) NULL AFTER birth_date,
    ADD COLUMN commune VARCHAR(100) NULL AFTER region,
    ADD COLUMN address VARCHAR(300) NULL AFTER commune;

-- Usuarios existentes: RUN único de 8 dígitos derivado del id y nombre separado
-- de forma conservadora para no bloquear el arranque.
UPDATE usuario SET run = LPAD(CAST(id AS CHAR), 8, '0') WHERE run IS NULL;
UPDATE usuario SET first_name = LEFT(name, 50), last_name = '' WHERE first_name IS NULL;

ALTER TABLE usuario
    MODIFY COLUMN run VARCHAR(9) NOT NULL,
    MODIFY COLUMN first_name VARCHAR(50) NOT NULL,
    MODIFY COLUMN last_name VARCHAR(100) NOT NULL,
    ADD CONSTRAINT uk_usuario_run UNIQUE (run);

ALTER TABLE producto
    ADD COLUMN code VARCHAR(50) NULL AFTER id,
    ADD COLUMN critical_stock INT NOT NULL DEFAULT 10 AFTER stock;

UPDATE producto SET code = LEFT(UPPER(id), 50) WHERE code IS NULL;
-- El esquema anterior permitía data URLs y textos más largos que el contrato v2.
-- Se recortan para que el ALTER no falle; las imágenes base64 dejan de viajar en
-- el catálogo (B-09).
UPDATE producto SET name = LEFT(name, 100) WHERE CHAR_LENGTH(name) > 100;
UPDATE producto SET description = LEFT(description, 500) WHERE CHAR_LENGTH(description) > 500;
UPDATE producto SET image = '' WHERE image LIKE 'data:%' OR CHAR_LENGTH(image) > 120;

ALTER TABLE producto
    MODIFY COLUMN code VARCHAR(50) NOT NULL,
    MODIFY COLUMN name VARCHAR(100) NOT NULL,
    MODIFY COLUMN price DECIMAL(12, 2) NOT NULL,
    MODIFY COLUMN image VARCHAR(120) NOT NULL,
    MODIFY COLUMN description VARCHAR(500) NOT NULL,
    ADD CONSTRAINT uk_producto_code UNIQUE (code);

UPDATE boleta SET customer_name = LEFT(customer_name, 100) WHERE CHAR_LENGTH(customer_name) > 100;
UPDATE boleta SET phone = LEFT(phone, 20) WHERE CHAR_LENGTH(phone) > 20;
UPDATE boleta SET email = LEFT(email, 100) WHERE CHAR_LENGTH(email) > 100;
UPDATE boleta SET address = LEFT(address, 300) WHERE CHAR_LENGTH(address) > 300;
UPDATE boleta SET commune = LEFT(commune, 100) WHERE CHAR_LENGTH(commune) > 100;
UPDATE boleta SET payment_method = LEFT(payment_method, 20) WHERE CHAR_LENGTH(payment_method) > 20;
UPDATE boleta SET status = LEFT(status, 25) WHERE CHAR_LENGTH(status) > 25;

ALTER TABLE boleta
    MODIFY COLUMN customer_name VARCHAR(100) NOT NULL,
    MODIFY COLUMN phone VARCHAR(20) NOT NULL,
    MODIFY COLUMN email VARCHAR(100) NOT NULL,
    MODIFY COLUMN address VARCHAR(300) NOT NULL,
    MODIFY COLUMN commune VARCHAR(100) NOT NULL,
    MODIFY COLUMN payment_method VARCHAR(20) NOT NULL,
    MODIFY COLUMN status VARCHAR(25) NOT NULL,
    MODIFY COLUMN total DECIMAL(12, 2) NOT NULL;

UPDATE detalle_boleta SET product_name = LEFT(product_name, 100) WHERE CHAR_LENGTH(product_name) > 100;

ALTER TABLE detalle_boleta
    MODIFY COLUMN product_name VARCHAR(100) NOT NULL,
    MODIFY COLUMN unit_price DECIMAL(12, 2) NOT NULL;

CREATE INDEX idx_boleta_created_at ON boleta (created_at);
CREATE INDEX idx_boleta_usuario ON boleta (usuario_id);
CREATE INDEX idx_detalle_boleta ON detalle_boleta (boleta_id);
CREATE INDEX idx_sesion_refresh_usuario ON sesion_refresh (user_id);

CREATE TABLE mensaje_contacto (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL,
    comment VARCHAR(500) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    status VARCHAR(20) NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

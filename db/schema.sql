-- ============================================================================
-- FIDECOMPRO - Esquema de base de datos (MySQL 8+)
-- Proyecto final - Programacion Cliente/Servidor Concurrente
--
-- Ejecutar una sola vez, como usuario administrador de MySQL:
--   mysql -u root -p < schema.sql
--
-- Crea:
--   1. La base de datos fidecompro.
--   2. Un usuario de aplicacion con privilegios minimos (nunca root).
--   3. Las cinco tablas del dominio con sus llaves y restricciones.
-- ============================================================================

CREATE DATABASE IF NOT EXISTS fidecompro
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_spanish_ci;

USE fidecompro;

-- ----------------------------------------------------------------------------
-- Usuario de aplicacion: principio de menor privilegio.
-- La aplicacion solo necesita manipular datos (DML), no alterar el esquema.
-- ADVERTENCIA DE SEGURIDAD: cambie esta contrasena antes de usar el sistema
-- fuera de un entorno academico y no la reutilice en otros servicios.
-- ----------------------------------------------------------------------------
CREATE USER IF NOT EXISTS 'fidecompro_app'@'localhost'
  IDENTIFIED BY 'Fidec0mpro#2026';

GRANT SELECT, INSERT, UPDATE, DELETE
  ON fidecompro.*
  TO 'fidecompro_app'@'localhost';

FLUSH PRIVILEGES;

-- ----------------------------------------------------------------------------
-- Tabla usuarios: operadores del sistema.
-- Guarda hash y salt de la contrasena, nunca el texto plano.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS usuarios (
  id              INT AUTO_INCREMENT PRIMARY KEY,
  identificacion  VARCHAR(20)  NOT NULL UNIQUE,
  nombre          VARCHAR(100) NOT NULL,
  nombre_usuario  VARCHAR(50)  NOT NULL UNIQUE,
  hash_contrasena CHAR(64)     NOT NULL,   -- SHA-256 en hexadecimal
  salt            CHAR(32)     NOT NULL,   -- 16 bytes aleatorios en hexadecimal
  rol             ENUM('ADMIN','CAJERO') NOT NULL DEFAULT 'CAJERO',
  activo          BOOLEAN      NOT NULL DEFAULT TRUE
) ENGINE = InnoDB;

-- ----------------------------------------------------------------------------
-- Tabla clientes: a quien se le factura.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS clientes (
  id             INT AUTO_INCREMENT PRIMARY KEY,
  identificacion VARCHAR(20)  NOT NULL UNIQUE,
  nombre         VARCHAR(100) NOT NULL,
  telefono       VARCHAR(25),
  correo         VARCHAR(100),
  direccion      VARCHAR(200)
) ENGINE = InnoDB;

-- ----------------------------------------------------------------------------
-- Tabla productos: inventario.
-- CHECK (stock >= 0): la base de datos es la ultima linea de defensa de la
-- regla de negocio "no vender mas de lo que existe" (HU-06).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS productos (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  codigo        VARCHAR(30)   NOT NULL UNIQUE,
  nombre        VARCHAR(100)  NOT NULL,
  precio_base   DECIMAL(12,2) NOT NULL CHECK (precio_base >= 0),
  stock         INT           NOT NULL CHECK (stock >= 0),
  tipo_impuesto ENUM('CANASTA_BASICA','GRAVADO','MEDICAMENTO') NOT NULL
) ENGINE = InnoDB;

-- ----------------------------------------------------------------------------
-- Tabla facturas: encabezado del comprobante (HU-04 / HU-05).
-- numero es NULL al insertar y se fija en la misma transaccion como
-- 'F-' + id con relleno de ceros: unico y consecutivo sin contadores aparte.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS facturas (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  numero     VARCHAR(12) UNIQUE,
  fecha      DATETIME      NOT NULL,
  cliente_id INT           NOT NULL,
  cajero     VARCHAR(50)   NOT NULL,
  subtotal   DECIMAL(12,2) NOT NULL,
  impuestos  DECIMAL(12,2) NOT NULL,
  total      DECIMAL(12,2) NOT NULL,
  CONSTRAINT fk_factura_cliente
    FOREIGN KEY (cliente_id) REFERENCES clientes(id)
) ENGINE = InnoDB;

-- ----------------------------------------------------------------------------
-- Tabla lineas_factura: detalle del comprobante.
-- Congela nombre, precio y tarifa al momento de la venta: una factura es una
-- foto historica que no cambia aunque el producto cambie despues.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS lineas_factura (
  id              INT AUTO_INCREMENT PRIMARY KEY,
  factura_id      INT           NOT NULL,
  producto_id     INT           NOT NULL,
  nombre_producto VARCHAR(100)  NOT NULL,
  cantidad        INT           NOT NULL CHECK (cantidad > 0),
  precio_unitario DECIMAL(12,2) NOT NULL,
  tarifa_impuesto DECIMAL(5,4)  NOT NULL,
  CONSTRAINT fk_linea_factura
    FOREIGN KEY (factura_id) REFERENCES facturas(id) ON DELETE CASCADE,
  CONSTRAINT fk_linea_producto
    FOREIGN KEY (producto_id) REFERENCES productos(id)
) ENGINE = InnoDB;

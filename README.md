# Fidecompro

Sistema de facturación cliente/servidor concurrente para una cadena de venta al por mayor. Proyecto final del curso **Programación Cliente-Servidor Concurrente** — Universidad Fidélitas, Bachillerato de Ingeniería en Seguridad Informática.

**Autor:** Michael Pozo López

## ¿Qué hace?

Varias cajas (clientes Swing) operan en paralelo contra un único servidor por sockets TCP. El servidor es el único dueño del estado, que persiste en **MySQL**: registra clientes y productos, emite facturas con número consecutivo, exporta el comprobante a un archivo de texto y controla el acceso con usuarios, contraseñas con hash+salt, sesiones con token y roles (ADMIN / CAJERO).

## Arquitectura

```
[Caja 1: Swing] ──┐
[Caja 2: Swing] ──┼── TCP :5001 ──> [Servidor concurrente] ── JDBC ──> [MySQL]
[Caja N: Swing] ──┘                  (un hilo por conexión)              fidecompro
```

Dos capas cliente-servidor: las cajas hablan con el servidor mediante un protocolo de texto propio (una petición, una respuesta), y el servidor habla con MySQL mediante JDBC. Las ventanas nunca tocan la base de datos.

| Paquete | Responsabilidad |
|---|---|
| `fidecompro.logica` | Dominio: `Persona` → `Cliente`/`Usuario`, `Documento` → `Factura`, `Producto`, enums `Rol` y `TipoImpuesto` |
| `fidecompro.red` | Protocolo, servidor multihilos, hilo de atención, sesiones con token |
| `fidecompro.persistencia` | Conexión y DAOs JDBC (`PreparedStatement`, transacciones) |
| `fidecompro.interfaz` | Ventanas Swing (login, menú, clientes, productos, facturación, usuarios, consola del servidor) |
| `fidecompro.seguridad` | Hash de contraseñas SHA-256 + salt (`SecureRandom`) |
| `fidecompro.excepciones` | Excepciones de negocio |

## Puntos técnicos destacables

- **Concurrencia real**: el descuento de stock es un `UPDATE ... SET stock = stock - ? WHERE ... AND stock >= ?` dentro de una transacción — si dos cajas venden la última unidad a la vez, InnoDB serializa y solo una gana; la otra recibe aviso de stock insuficiente. Nunca stock negativo.
- **Transacciones ACID**: la factura (descuento de stock + encabezado + líneas) se confirma o revierte completa.
- **Autorización en el servidor**: el rol vive en la sesión del servidor, no en la GUI. Un socket "a mano" con rol de cajero recibe `DENEGADO` en operaciones de administrador.
- **Seguridad de credenciales**: contraseñas almacenadas como SHA-256(salt + contraseña); la base de datos se accede con un usuario de privilegios mínimos, nunca root; SQL 100 % parametrizado (sin concatenación).
- **Número de factura único y consecutivo** emitido por `AUTO_INCREMENT` dentro de la transacción.

## Requisitos

- JDK 17 o superior (desarrollado en NetBeans)
- MySQL Server 8+
- MySQL Connector/J (ver `lib/LEEME.txt`)

## Puesta en marcha

1. Crear la base de datos y el usuario de aplicación:

   ```
   mysql -u root -p < db/schema.sql
   ```

2. Colocar el jar de MySQL Connector/J en `lib/` (instrucciones en `lib/LEEME.txt`).
3. Abrir el proyecto en NetBeans y ejecutar (`F6`). Se abren la consola del servidor (auto-inicia en el puerto 5001) y el lanzador de cajas.
4. Primer ingreso: usuario `admin`, contraseña `admin123` (sembrado automáticamente si la tabla de usuarios está vacía). Cambiar esa contraseña creando un administrador propio es el primer paso recomendado.

## Advertencia de seguridad

Proyecto académico: el canal TCP va en texto plano (sin TLS) y las credenciales de la base de datos viven en el código fuente. Ambas cosas están señaladas con comentarios en el código y serían inaceptables en producción, donde lo correcto sería TLS para el canal y un gestor de secretos o variables de entorno para las credenciales.

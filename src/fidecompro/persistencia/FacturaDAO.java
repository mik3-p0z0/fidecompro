package fidecompro.persistencia;

import fidecompro.excepciones.DatosInvalidosException;
import fidecompro.logica.Factura;
import fidecompro.logica.LineaFactura;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;

/*
 * DAO de facturas: la operacion mas importante del sistema y la unica
 * que usa una TRANSACCION explicita.
 *
 * ¿Por que? Una factura son varias escrituras que deben ocurrir TODAS o
 * NINGUNA (atomicidad, la A de ACID):
 *   1. Descontar stock de cada producto.
 *   2. Insertar el encabezado de la factura.
 *   3. Insertar cada linea del detalle.
 * Si algo falla a mitad de camino (p. ej. la ultima linea no tiene
 * stock), rollback() deshace TODO: no quedan facturas a medias ni stock
 * descontado sin factura.
 *
 * En el avance anterior esta atomicidad se lograba con candados
 * (synchronized) sobre archivos; ahora la garantiza el motor InnoDB con
 * bloqueos de fila + transacciones: exclusion mutua mas fina y ademas
 * durable ante caidas (la D de ACID, que los candados no daban).
 */
public final class FacturaDAO {

    private FacturaDAO() {
    }

    /*
     * Crea la factura de forma transaccional (HU-04 + HU-06) y asigna el
     * numero consecutivo emitido por la base de datos (HU-05).
     *
     * Lanza DatosInvalidosException con un mensaje de negocio claro si el
     * cliente o un producto no existen o si el stock no alcanza; en ese
     * caso NADA queda escrito.
     */
    public static void crear(Factura factura)
            throws SQLException, DatosInvalidosException {
        try (Connection con = BaseDatos.conectar()) {
            try {
                // Inicio de la transaccion: nada se confirma hasta commit().
                con.setAutoCommit(false);

                int clienteId = ClienteDAO.obtenerId(
                        con, factura.getCliente().getIdentificacion());
                if (clienteId < 0) {
                    throw new DatosInvalidosException("El cliente '"
                            + factura.getCliente().getIdentificacion()
                            + "' no existe.");
                }

                /*
                 * Descuento de stock linea por linea. descontarStock() es
                 * el UPDATE condicionado atomico: si dos cajas compiten por
                 * las ultimas unidades, InnoDB serializa los UPDATE sobre
                 * la fila y solo una caja logra descontar (HU-06).
                 */
                for (LineaFactura linea : factura.getLineas()) {
                    boolean descontado = ProductoDAO.descontarStock(
                            con, linea.getCodigoProducto(), linea.getCantidad());
                    if (!descontado) {
                        throw new DatosInvalidosException(
                                "Stock insuficiente de '"
                                + linea.getNombreProducto() + "'.");
                    }
                }

                // Encabezado. El numero queda NULL: lo emite el id.
                String sqlFactura = "INSERT INTO facturas (numero, fecha, "
                        + "cliente_id, cajero, subtotal, impuestos, total) "
                        + "VALUES (NULL, ?, ?, ?, ?, ?, ?)";
                int facturaId;
                try (PreparedStatement ps = con.prepareStatement(
                        sqlFactura, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setTimestamp(1, Timestamp.valueOf(factura.getFecha()));
                    ps.setInt(2, clienteId);
                    ps.setString(3, factura.getNombreCajero());
                    ps.setDouble(4, factura.getSubtotal());
                    ps.setDouble(5, factura.getTotalImpuestos());
                    ps.setDouble(6, factura.getTotal());
                    ps.executeUpdate();
                    try (ResultSet claves = ps.getGeneratedKeys()) {
                        claves.next();
                        facturaId = claves.getInt(1);
                    }
                }

                /*
                 * Numero unico y consecutivo derivado del AUTO_INCREMENT:
                 * F-000001, F-000002, ... El motor garantiza que dos
                 * transacciones nunca reciben el mismo id.
                 */
                String numero = String.format("F-%06d", facturaId);
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE facturas SET numero = ? WHERE id = ?")) {
                    ps.setString(1, numero);
                    ps.setInt(2, facturaId);
                    ps.executeUpdate();
                }

                // Detalle: precio y tarifa congelados en cada linea.
                String sqlLinea = "INSERT INTO lineas_factura (factura_id, "
                        + "producto_id, nombre_producto, cantidad, "
                        + "precio_unitario, tarifa_impuesto) "
                        + "VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(sqlLinea)) {
                    for (LineaFactura linea : factura.getLineas()) {
                        int productoId = ProductoDAO.obtenerId(
                                con, linea.getCodigoProducto());
                        ps.setInt(1, facturaId);
                        ps.setInt(2, productoId);
                        ps.setString(3, linea.getNombreProducto());
                        ps.setInt(4, linea.getCantidad());
                        ps.setDouble(5, linea.getPrecioUnitario());
                        ps.setDouble(6, linea.getTarifaImpuesto());
                        ps.executeUpdate();
                    }
                }

                // Punto de no retorno: TODO se vuelve visible y durable.
                con.commit();
                factura.asignarNumero(numero);

            } catch (SQLException | DatosInvalidosException e) {
                con.rollback(); // deshace stock, encabezado y lineas
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }
}

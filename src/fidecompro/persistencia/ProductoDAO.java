package fidecompro.persistencia;

import fidecompro.excepciones.DatosInvalidosException;
import fidecompro.logica.Producto;
import fidecompro.logica.TipoImpuesto;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;

/*
 * DAO de productos (inventario).
 *
 * La operacion clave es descontarStock(): un UPDATE condicionado que
 * verifica y descuenta EN UNA SOLA instruccion. El motor InnoDB bloquea
 * la fila mientras la ejecuta, asi que dos cajas vendiendo la ultima
 * unidad no pueden ganar ambas: exactamente el requisito de la HU-06.
 */
public final class ProductoDAO {

    private ProductoDAO() {
    }

    private static Producto mapear(ResultSet rs)
            throws SQLException, DatosInvalidosException {
        return new Producto(
                rs.getString("codigo"),
                rs.getString("nombre"),
                rs.getDouble("precio_base"),
                rs.getInt("stock"),
                TipoImpuesto.valueOf(rs.getString("tipo_impuesto")));
    }

    public static ArrayList<Producto> listar()
            throws SQLException, DatosInvalidosException {
        String sql = "SELECT codigo, nombre, precio_base, stock, tipo_impuesto "
                   + "FROM productos ORDER BY id";
        ArrayList<Producto> productos = new ArrayList<>();
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                productos.add(mapear(rs));
            }
        }
        return productos;
    }

    /* Devuelve false si el codigo ya existe (UNIQUE). */
    public static boolean insertar(Producto p) throws SQLException {
        String sql = "INSERT INTO productos (codigo, nombre, precio_base, "
                   + "stock, tipo_impuesto) VALUES (?, ?, ?, ?, ?)";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getCodigo());
            ps.setString(2, p.getNombre());
            ps.setDouble(3, p.getPrecioBase());
            ps.setInt(4, p.getStock());
            ps.setString(5, p.getTipoImpuesto().name());
            ps.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            return false;
        }
    }

    public static boolean actualizar(Producto p) throws SQLException {
        String sql = "UPDATE productos SET nombre = ?, precio_base = ?, "
                   + "stock = ?, tipo_impuesto = ? WHERE codigo = ?";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getNombre());
            ps.setDouble(2, p.getPrecioBase());
            ps.setInt(3, p.getStock());
            ps.setString(4, p.getTipoImpuesto().name());
            ps.setString(5, p.getCodigo());
            return ps.executeUpdate() > 0;
        }
    }

    /* Busca un producto por codigo DENTRO de una transaccion en curso
     * (recibe la conexion del llamador). Devuelve null si no existe. */
    public static Producto buscarPorCodigo(Connection con, String codigo)
            throws SQLException, DatosInvalidosException {
        String sql = "SELECT codigo, nombre, precio_base, stock, tipo_impuesto "
                   + "FROM productos WHERE codigo = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, codigo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public static int obtenerId(Connection con, String codigo)
            throws SQLException {
        String sql = "SELECT id FROM productos WHERE codigo = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, codigo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    /*
     * NUCLEO DE LA HU-06: verificar y descontar stock en UNA operacion
     * atomica. La condicion "AND stock >= ?" va dentro del propio UPDATE:
     *   - Si hay stock, InnoDB bloquea la fila, descuenta y devuelve 1.
     *   - Si no alcanza, no modifica nada y devuelve 0.
     * No existe ventana entre verificar y descontar: la verificacion ES
     * parte de la escritura. Ademas el CHECK (stock >= 0) de la tabla
     * respalda la regla incluso ante un error de programacion.
     *
     * Recibe la conexion de la transaccion de facturacion: el descuento
     * se confirma o revierte JUNTO con la factura (todo o nada).
     */
    public static boolean descontarStock(Connection con, String codigo,
                                         int cantidad) throws SQLException {
        String sql = "UPDATE productos SET stock = stock - ? "
                   + "WHERE codigo = ? AND stock >= ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setString(2, codigo);
            ps.setInt(3, cantidad);
            return ps.executeUpdate() > 0;
        }
    }
}

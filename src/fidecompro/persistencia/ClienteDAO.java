package fidecompro.persistencia;

import fidecompro.logica.Cliente;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;

/*
 * DAO de clientes. Mismo patron que UsuarioDAO: SQL parametrizado,
 * conexiones de vida corta, duplicados resueltos por la restriccion
 * UNIQUE de la tabla (atomico, sin candados en el servidor).
 */
public final class ClienteDAO {

    private ClienteDAO() {
    }

    private static Cliente mapear(ResultSet rs) throws SQLException {
        return new Cliente(
                rs.getString("identificacion"),
                rs.getString("nombre"),
                rs.getString("telefono"),
                rs.getString("correo"),
                rs.getString("direccion"));
    }

    public static ArrayList<Cliente> listar() throws SQLException {
        String sql = "SELECT identificacion, nombre, telefono, correo, "
                   + "direccion FROM clientes ORDER BY id";
        ArrayList<Cliente> clientes = new ArrayList<>();
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                clientes.add(mapear(rs));
            }
        }
        return clientes;
    }

    /* Devuelve false si la identificacion ya existe (UNIQUE). */
    public static boolean insertar(Cliente c) throws SQLException {
        String sql = "INSERT INTO clientes (identificacion, nombre, telefono, "
                   + "correo, direccion) VALUES (?, ?, ?, ?, ?)";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c.getIdentificacion());
            ps.setString(2, c.getNombre());
            ps.setString(3, c.getTelefono());
            ps.setString(4, c.getCorreo());
            ps.setString(5, c.getDireccion());
            ps.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            return false;
        }
    }

    /*
     * Actualiza por identificacion (la llave de negocio no se edita).
     * Un solo UPDATE atomico: desaparece el leer-modificar-guardar del
     * avance anterior y con el, el riesgo de lost update.
     */
    public static boolean actualizar(Cliente c) throws SQLException {
        String sql = "UPDATE clientes SET nombre = ?, telefono = ?, "
                   + "correo = ?, direccion = ? WHERE identificacion = ?";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c.getNombre());
            ps.setString(2, c.getTelefono());
            ps.setString(3, c.getCorreo());
            ps.setString(4, c.getDireccion());
            ps.setString(5, c.getIdentificacion());
            return ps.executeUpdate() > 0;
        }
    }

    /* id interno (llave primaria) de un cliente, para la FK de facturas.
     * Devuelve -1 si no existe. */
    public static int obtenerId(Connection con, String identificacion)
            throws SQLException {
        String sql = "SELECT id FROM clientes WHERE identificacion = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, identificacion);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }
}

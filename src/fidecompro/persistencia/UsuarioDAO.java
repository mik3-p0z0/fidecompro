package fidecompro.persistencia;

import fidecompro.logica.Rol;
import fidecompro.logica.Usuario;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;

/*
 * DAO (Data Access Object) de usuarios: todo el SQL de la tabla usuarios
 * vive aqui y en ningun otro lugar.
 *
 * SEGURIDAD: siempre PreparedStatement con parametros (?), nunca
 * concatenacion de cadenas en el SQL. Es la defensa estandar contra
 * inyeccion SQL (OWASP Top 10 A03).
 */
public final class UsuarioDAO {

    private UsuarioDAO() {
    }

    /* Reconstruye el objeto de dominio desde la fila actual del ResultSet. */
    private static Usuario mapear(ResultSet rs) throws SQLException {
        return Usuario.desdeBaseDatos(
                rs.getString("identificacion"),
                rs.getString("nombre"),
                rs.getString("nombre_usuario"),
                rs.getString("hash_contrasena"),
                rs.getString("salt"),
                Rol.valueOf(rs.getString("rol")),
                rs.getBoolean("activo"));
    }

    /* Busca por nombre de usuario (login). Devuelve null si no existe. */
    public static Usuario buscarPorNombreUsuario(String nombreUsuario)
            throws SQLException {
        String sql = "SELECT identificacion, nombre, nombre_usuario, "
                   + "hash_contrasena, salt, rol, activo "
                   + "FROM usuarios WHERE nombre_usuario = ?";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombreUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public static ArrayList<Usuario> listar() throws SQLException {
        String sql = "SELECT identificacion, nombre, nombre_usuario, "
                   + "hash_contrasena, salt, rol, activo "
                   + "FROM usuarios ORDER BY id";
        ArrayList<Usuario> usuarios = new ArrayList<>();
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                usuarios.add(mapear(rs));
            }
        }
        return usuarios;
    }

    public static int contar() throws SQLException {
        String sql = "SELECT COUNT(*) FROM usuarios";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /*
     * Inserta un usuario nuevo. Devuelve false si ya existe uno con la
     * misma identificacion o el mismo login: las restricciones UNIQUE de
     * la tabla detectan el duplicado de forma ATOMICA — no hay ventana
     * entre "consultar si existe" y "insertar" que otra conexion pueda
     * aprovechar (a diferencia del enfoque leer-verificar-guardar del
     * avance anterior, que exigia candados).
     */
    public static boolean insertar(Usuario u) throws SQLException {
        String sql = "INSERT INTO usuarios (identificacion, nombre, "
                   + "nombre_usuario, hash_contrasena, salt, rol, activo) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getIdentificacion());
            ps.setString(2, u.getNombre());
            ps.setString(3, u.getNombreUsuario());
            ps.setString(4, u.getHashContrasena());
            ps.setString(5, u.getSalt());
            ps.setString(6, u.getRol().name());
            ps.setBoolean(7, u.isActivo());
            ps.executeUpdate();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            return false; // UNIQUE violada: duplicado
        }
    }

    /* Cambia el estado activo/inactivo. Devuelve false si no existe. */
    public static boolean cambiarEstado(String nombreUsuario, boolean activo)
            throws SQLException {
        String sql = "UPDATE usuarios SET activo = ? WHERE nombre_usuario = ?";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setBoolean(1, activo);
            ps.setString(2, nombreUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    /* Administradores activos: usado por la salvaguarda que impide
     * desactivar al ultimo admin (auto-bloqueo del sistema). */
    public static int contarAdminsActivos() throws SQLException {
        String sql = "SELECT COUNT(*) FROM usuarios "
                   + "WHERE rol = 'ADMIN' AND activo = TRUE";
        try (Connection con = BaseDatos.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }
}

package fidecompro.persistencia;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/*
 * FABRICA DE CONEXIONES a la base de datos MySQL.
 * Unico punto del sistema que conoce la URL y las credenciales:
 * los DAO piden conexiones aqui y nunca las construyen por su cuenta.
 *
 * ADVERTENCIA DE SEGURIDAD: las credenciales en codigo fuente son
 * aceptables solo en un proyecto academico. En produccion irian en una
 * variable de entorno o en un gestor de secretos, y el canal usaria TLS.
 */
public final class BaseDatos {

    /* Servidor MySQL local, puerto por defecto, esquema fidecompro. */
    private static final String URL =
            "jdbc:mysql://localhost:3306/fidecompro"
            + "?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC";

    /* Usuario de aplicacion con privilegios minimos (ver db/schema.sql).
     * Nunca root: si la aplicacion se ve comprometida, el dano se limita
     * a los datos de este esquema. */
    private static final String USUARIO = "fidecompro_app";
    private static final String CONTRASENA = "Fidec0mpro#2026";

    private BaseDatos() {
    }

    /*
     * Abre una conexion nueva. Cada operacion del servidor usa la suya
     * dentro de un try-with-resources: abrir, usar, cerrar. Simple y
     * suficiente para la escala de este proyecto.
     */
    public static Connection conectar() throws SQLException {
        return DriverManager.getConnection(URL, USUARIO, CONTRASENA);
    }

    /* Prueba de vida usada por el servidor al arrancar. */
    public static boolean disponible() {
        try (Connection c = conectar()) {
            return c.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }
}

package fidecompro.red;

import fidecompro.logica.Usuario;
import fidecompro.persistencia.BaseDatos;
import fidecompro.persistencia.UsuarioDAO;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.sql.SQLException;
import java.util.function.Consumer;

/*
 * NUCLEO DEL SERVIDOR de Fidecompro (sin GUI)
 *
 *   [EDT Swing]         -> VentanaServidor (botones y log)
 *   [hilo aceptador]    -> bucle en accept(), delega y regresa
 *   [HiloCliente x N]   -> una peticion por conexion, en paralelo
 *
 * CONCURRENCIA, version final: los tres candados por archivo del avance
 * anterior desaparecieron. La exclusion mutua vive ahora en MySQL:
 *   - Restricciones UNIQUE detectan duplicados de forma atomica.
 *   - UPDATE condicionado + bloqueo de fila de InnoDB protegen el stock.
 *   - Transacciones dan atomicidad a la factura completa (todo o nada).
 * El servidor queda como coordinador: autentica, autoriza por rol y
 * traduce protocolo <-> DAOs; el arbitraje entre hilos lo hace el motor
 * de la base de datos, que esta construido exactamente para eso.
 */
public class ServidorFidecompro {

    private ServerSocket serverSocket;
    private Thread hiloAceptador;

    /* volatile: la escribe el EDT (boton Detener) y la lee el aceptador;
     * garantiza visibilidad inmediata del cambio entre hilos. */
    private volatile boolean activo = false;

    private final Consumer<String> log;

    public ServidorFidecompro(Consumer<String> log) {
        this.log = log;
    }

    public synchronized void iniciar() throws IOException {
        if (activo) {
            return;
        }

        /*
         * Verificacion temprana: sin base de datos no hay sistema.
         * Fallar aqui, con un mensaje claro, evita que cada peticion
         * muera despues con errores crípticos.
         */
        if (!BaseDatos.disponible()) {
            throw new IOException("No hay conexión con MySQL. Verifique que "
                    + "el servicio esté iniciado y que db/schema.sql fue "
                    + "ejecutado (base de datos 'fidecompro').");
        }
        log.accept("Conexión con MySQL verificada (base de datos fidecompro).");

        serverSocket = new ServerSocket(Protocolo.PUERTO);
        activo = true;

        // Primer arranque: garantizar que exista al menos un operador,
        // o nadie podria iniciar sesion jamas.
        sembrarUsuarioInicial();

        hiloAceptador = new Thread(this::aceptarClientes, "aceptador-fidecompro");
        hiloAceptador.setDaemon(true);
        hiloAceptador.start();

        log.accept("Servidor Fidecompro iniciado. Escuchando en el puerto "
                + Protocolo.PUERTO + "...");
    }

    private void aceptarClientes() {
        int contador = 0;
        while (activo) {
            try {
                Socket socketCliente = serverSocket.accept(); // bloquea
                contador++;
                log.accept("Conexión #" + contador + " aceptada desde "
                        + socketCliente.getRemoteSocketAddress());
                new Thread(new HiloCliente(socketCliente, log),
                           "caja-" + contador).start();
            } catch (SocketException e) {
                if (activo) {
                    log.accept("Error en el socket de escucha: " + e.getMessage());
                }
                // Si !activo: detener() cerro el socket para despertarnos.
            } catch (IOException e) {
                log.accept("Error aceptando conexión: " + e.getMessage());
            }
        }
        log.accept("Servidor detenido.");
    }

    public synchronized void detener() {
        if (!activo) {
            return;
        }
        activo = false;
        try {
            serverSocket.close(); // despierta al accept() con SocketException
        } catch (IOException e) {
            log.accept("Error al cerrar el socket de escucha: " + e.getMessage());
        }
    }

    public boolean estaActivo() {
        return activo;
    }

    /*
     * Crea el operador inicial admin/admin123 SOLO si la tabla de
     * usuarios esta vacia. La contrasena se guarda hasheada con salt
     * (lo hace el constructor de Usuario, nunca se persiste en claro).
     */
    private void sembrarUsuarioInicial() {
        try {
            if (UsuarioDAO.contar() == 0) {
                UsuarioDAO.insertar(new Usuario("0-0000-0000", "Administrador",
                                                "admin", "admin123",
                                                fidecompro.logica.Rol.ADMIN, true));
                log.accept("Usuario inicial creado -> usuario: admin / contraseña: admin123");
            }
        } catch (SQLException e) {
            log.accept("No se pudo sembrar el usuario inicial: " + e.getMessage());
        }
    }
}

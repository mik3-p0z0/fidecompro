package fidecompro.red;

import fidecompro.excepciones.DatosInvalidosException;
import fidecompro.logica.Cliente;
import fidecompro.logica.Factura;
import fidecompro.logica.Producto;
import fidecompro.logica.Rol;
import fidecompro.logica.TipoImpuesto;
import fidecompro.logica.Usuario;
import fidecompro.persistencia.BaseDatos;
import fidecompro.persistencia.ClienteDAO;
import fidecompro.persistencia.FacturaDAO;
import fidecompro.persistencia.ProductoDAO;
import fidecompro.persistencia.UsuarioDAO;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/*
 * HILO DE ATENCION de UN cliente (thread-per-connection): N cajas, mas
 * el admin gestionando usuarios, se atienden en paralelo.
 *
 * AUTORIZACION EN DOS PASOS, ahora del lado servidor:
 *   1. Autenticacion: todo comando (salvo LOGIN) presenta un token; si
 *      no corresponde a una sesion viva -> DENEGADO.
 *   2. Autorizacion: los comandos de escritura y de gestion de usuarios
 *      exigen ademas rol ADMIN en la SESION DEL SERVIDOR (no en lo que
 *      diga la GUI, a la que se puede esquivar con un socket a mano).
 *
 * La concurrencia sobre los datos la arbitra MySQL (UNIQUE, bloqueos de
 * fila, transacciones); este hilo ya no toma candados.
 */
public class HiloCliente implements Runnable {

    private final Socket socket;
    private final Consumer<String> log;

    public HiloCliente(Socket socket, Consumer<String> log) {
        this.socket = socket;
        this.log = log;
    }

    @Override
    public void run() {
        String direccion = String.valueOf(socket.getRemoteSocketAddress());
        try (Socket s = socket;
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(s.getInputStream(),
                                           StandardCharsets.UTF_8));
             PrintWriter salida = new PrintWriter(
                     new OutputStreamWriter(s.getOutputStream(),
                                            StandardCharsets.UTF_8), true)) {

            String peticion = entrada.readLine();
            if (peticion == null) {
                log.accept("[" + direccion + "] conexión cerrada sin datos.");
                return;
            }

            // Seguridad: no registrar contrasenas en la bitacora.
            log.accept("[" + direccion + "] Petición: " + censurar(peticion));

            /*
             * BLINDAJE: un hilo de atencion NUNCA debe morir sin responder.
             * Cualquier RuntimeException inesperada se convierte en un
             * ERROR controlado SIN detalles internos (no se le regala el
             * stack trace a la red).
             */
            String respuesta;
            try {
                respuesta = procesar(peticion);
            } catch (RuntimeException e) {
                log.accept("[" + direccion + "] ERROR INTERNO procesando la petición: " + e);
                respuesta = Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                        + "Error interno del servidor";
            }
            salida.println(respuesta);

            /* En la bitacora, el token emitido por LOGIN se trunca: la
             * respuesta real (con el token completo) ya viajo a la caja. */
            String respuestaLog = respuesta;
            if (peticion.startsWith(Protocolo.CMD_LOGIN + Protocolo.SEP_CAMPO)
                    && respuesta.startsWith(Protocolo.RSP_OK + Protocolo.SEP_CAMPO)) {
                int ultimoSep = respuesta.lastIndexOf(Protocolo.SEP_CAMPO);
                if (respuesta.length() - ultimoSep > 9) {
                    respuestaLog = respuesta.substring(0, ultimoSep + 9) + "…";
                }
            }
            log.accept("[" + direccion + "] Respuesta: " + resumir(respuestaLog));

        } catch (IOException e) {
            log.accept("[" + direccion + "] Error de E/S: " + e.getMessage());
        }
    }

    /*
     * Router del protocolo. LOGIN es el unico comando sin sesion; todo
     * lo demas canjea el token (p[1]) por la Sesion del servidor y aplica
     * la politica de roles ANTES de tocar la base de datos.
     */
    private String procesar(String peticion) {
        String[] p = peticion.split(Protocolo.SEP_CAMPO_REGEX, -1);
        String comando = p[0];

        if (comando.equals(Protocolo.CMD_LOGIN)) {
            return procesarLogin(p);
        }

        // Paso 1: autenticacion por token.
        Sesion sesion = (p.length >= 2) ? GestorSesiones.obtener(p[1]) : null;
        if (sesion == null) {
            return Protocolo.RSP_DENEGADO;
        }

        // Paso 2: autorizacion por rol (el rol vive en el servidor).
        if (requiereAdmin(comando) && !sesion.esAdmin()) {
            log.accept("AUTORIZACIÓN RECHAZADA: '" + sesion.getNombreUsuario()
                    + "' (CAJERO) intentó " + comando);
            return Protocolo.RSP_DENEGADO;
        }

        switch (comando) {
            case Protocolo.CMD_LOGOUT:                 return procesarLogout(p);
            case Protocolo.CMD_CREAR_CLIENTE:          return procesarCrearCliente(p);
            case Protocolo.CMD_EDITAR_CLIENTE:         return procesarEditarCliente(p);
            case Protocolo.CMD_LISTAR_CLIENTES:        return procesarListarClientes();
            case Protocolo.CMD_CREAR_PRODUCTO:         return procesarCrearProducto(p);
            case Protocolo.CMD_EDITAR_PRODUCTO:        return procesarEditarProducto(p);
            case Protocolo.CMD_LISTAR_PRODUCTOS:       return procesarListarProductos();
            case Protocolo.CMD_CREAR_FACTURA:          return procesarCrearFactura(p, sesion);
            case Protocolo.CMD_CREAR_USUARIO:          return procesarCrearUsuario(p);
            case Protocolo.CMD_LISTAR_USUARIOS:        return procesarListarUsuarios();
            case Protocolo.CMD_CAMBIAR_ESTADO_USUARIO: return procesarCambiarEstadoUsuario(p);
            default:
                return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                        + "Comando no reconocido";
        }
    }

    /* Politica de autorizacion en UN solo lugar: facil de leer y auditar.
     * Escrituras de catalogo y gestion de usuarios: solo ADMIN.
     * Listados y facturacion: cualquier sesion valida (el cajero factura). */
    private boolean requiereAdmin(String comando) {
        switch (comando) {
            case Protocolo.CMD_CREAR_CLIENTE:
            case Protocolo.CMD_EDITAR_CLIENTE:
            case Protocolo.CMD_CREAR_PRODUCTO:
            case Protocolo.CMD_EDITAR_PRODUCTO:
            case Protocolo.CMD_CREAR_USUARIO:
            case Protocolo.CMD_LISTAR_USUARIOS:
            case Protocolo.CMD_CAMBIAR_ESTADO_USUARIO:
                return true;
            default:
                return false;
        }
    }

    // ─── LOGIN|usuario|contrasena ────────────────────────────────────────
    /*
     * HU-01. Verifica hash+salt y estado activo contra la base de datos
     * y, si todo esta bien, abre una sesion y devuelve su token:
     * OK|nombreCompleto|ROL|token
     */
    private String procesarLogin(String[] p) {
        if (p.length != 3) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para LOGIN";
        }
        String nombreUsuario = p[1], contrasena = p[2];
        try {
            Usuario u = UsuarioDAO.buscarPorNombreUsuario(nombreUsuario);
            if (u != null && u.verificarContrasena(contrasena) && u.isActivo()) {
                Sesion sesion = GestorSesiones.abrir(u.getNombreUsuario(),
                                                     u.getNombre(), u.getRol());
                return Protocolo.RSP_OK
                        + Protocolo.SEP_CAMPO + u.getNombre()
                        + Protocolo.SEP_CAMPO + u.getRol().name()
                        + Protocolo.SEP_CAMPO + sesion.getToken();
            }
            // Mensaje generico: no se revela si fallo usuario o contrasena.
            return Protocolo.RSP_DENEGADO;
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── LOGOUT|token ────────────────────────────────────────────────────
    private String procesarLogout(String[] p) {
        GestorSesiones.cerrar(p[1]);
        return Protocolo.RSP_OK + Protocolo.SEP_CAMPO + "Sesión cerrada";
    }

    // ─── CREAR_CLIENTE|token|ident|nombre|telefono|correo|direccion ─────
    private String procesarCrearCliente(String[] p) {
        if (p.length != 7) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para CREAR_CLIENTE";
        }
        String ident = p[2], nombre = p[3], tel = p[4], correo = p[5], dir = p[6];
        if (ident.isEmpty() || nombre.isEmpty()) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Identificación y nombre son obligatorios";
        }
        try {
            // El UNIQUE de la tabla decide el duplicado de forma atomica.
            boolean insertado = ClienteDAO.insertar(
                    new Cliente(ident, nombre, tel, correo, dir));
            return insertado
                    ? Protocolo.RSP_OK + Protocolo.SEP_CAMPO + ident
                    : Protocolo.RSP_DUPLICADO + Protocolo.SEP_CAMPO + ident;
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── EDITAR_CLIENTE|token|ident|nombre|telefono|correo|direccion ────
    /*
     * La identificacion es la LLAVE del registro: no se edita, se usa
     * para localizarlo. El UPDATE es una operacion atomica en la BD: si
     * dos cajas editan al mismo cliente a la vez, la ultima gana pero
     * ninguna corrompe (adios al lost update del leer-modificar-guardar).
     */
    private String procesarEditarCliente(String[] p) {
        if (p.length != 7) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para EDITAR_CLIENTE";
        }
        String ident = p[2], nombre = p[3], tel = p[4], correo = p[5], dir = p[6];
        if (ident.isEmpty() || nombre.isEmpty()) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Identificación y nombre son obligatorios";
        }
        try {
            boolean actualizado = ClienteDAO.actualizar(
                    new Cliente(ident, nombre, tel, correo, dir));
            return actualizado
                    ? Protocolo.RSP_OK + Protocolo.SEP_CAMPO + ident
                    : Protocolo.RSP_NO_ENCONTRADO + Protocolo.SEP_CAMPO + ident;
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── LISTAR_CLIENTES|token ───────────────────────────────────────────
    private String procesarListarClientes() {
        try {
            ArrayList<Cliente> clientes = ClienteDAO.listar();
            StringBuilder sb = new StringBuilder(Protocolo.RSP_OK);
            for (Cliente c : clientes) {
                sb.append(Protocolo.SEP_REGISTRO)
                  .append(c.getIdentificacion()).append(Protocolo.SEP_CAMPO)
                  .append(c.getNombre()).append(Protocolo.SEP_CAMPO)
                  .append(c.getTelefono()).append(Protocolo.SEP_CAMPO)
                  .append(c.getCorreo()).append(Protocolo.SEP_CAMPO)
                  .append(c.getDireccion());
            }
            return sb.toString();
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── CREAR_PRODUCTO|token|codigo|nombre|precio|stock|TIPO ───────────
    private String procesarCrearProducto(String[] p) {
        if (p.length != 7) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para CREAR_PRODUCTO";
        }
        try {
            String codigo = p[2], nombre = p[3];
            if (codigo.isEmpty() || nombre.isEmpty()) {
                return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                        + "Código y nombre son obligatorios";
            }
            double precio = Double.parseDouble(p[4]);
            int stock = Integer.parseInt(p[5]);
            TipoImpuesto tipo = TipoImpuesto.valueOf(p[6]);

            // El constructor de Producto valida negativos y lanza
            // DatosInvalidosException: el dominio es el guardian.
            boolean insertado = ProductoDAO.insertar(
                    new Producto(codigo, nombre, precio, stock, tipo));
            return insertado
                    ? Protocolo.RSP_OK + Protocolo.SEP_CAMPO + codigo
                    : Protocolo.RSP_DUPLICADO + Protocolo.SEP_CAMPO + codigo;
        } catch (NumberFormatException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Precio o stock no son números válidos";
        } catch (IllegalArgumentException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Tipo de impuesto desconocido";
        } catch (DatosInvalidosException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO + e.getMessage();
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── EDITAR_PRODUCTO|token|codigo|nombre|precio|stock|TIPO ──────────
    /*
     * Se construye un Producto nuevo para que el constructor re-valide
     * las reglas de negocio (sin negativos) igual que en la creacion:
     * un solo lugar para la regla.
     */
    private String procesarEditarProducto(String[] p) {
        if (p.length != 7) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para EDITAR_PRODUCTO";
        }
        try {
            String codigo = p[2], nombre = p[3];
            if (codigo.isEmpty() || nombre.isEmpty()) {
                return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                        + "Código y nombre son obligatorios";
            }
            double precio = Double.parseDouble(p[4]);
            int stock = Integer.parseInt(p[5]);
            TipoImpuesto tipo = TipoImpuesto.valueOf(p[6]);

            boolean actualizado = ProductoDAO.actualizar(
                    new Producto(codigo, nombre, precio, stock, tipo));
            return actualizado
                    ? Protocolo.RSP_OK + Protocolo.SEP_CAMPO + codigo
                    : Protocolo.RSP_NO_ENCONTRADO + Protocolo.SEP_CAMPO + codigo;
        } catch (NumberFormatException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Precio o stock no son números válidos";
        } catch (IllegalArgumentException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Tipo de impuesto desconocido";
        } catch (DatosInvalidosException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO + e.getMessage();
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── LISTAR_PRODUCTOS|token ──────────────────────────────────────────
    private String procesarListarProductos() {
        try {
            ArrayList<Producto> productos = ProductoDAO.listar();
            StringBuilder sb = new StringBuilder(Protocolo.RSP_OK);
            for (Producto pr : productos) {
                sb.append(Protocolo.SEP_REGISTRO)
                  .append(pr.getCodigo()).append(Protocolo.SEP_CAMPO)
                  .append(pr.getNombre()).append(Protocolo.SEP_CAMPO)
                  .append(pr.getPrecioBase()).append(Protocolo.SEP_CAMPO)
                  .append(pr.getStock()).append(Protocolo.SEP_CAMPO)
                  .append(pr.getTipoImpuesto().name());
            }
            return sb.toString();
        } catch (DatosInvalidosException | SQLException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO + e.getMessage();
        }
    }

    // ─── CREAR_FACTURA|token|identCliente|n|cod1|cant1|...|codN|cantN ───
    /*
     * HU-04 + HU-05 + HU-06, el cierre del proyecto.
     *
     * El numero de lineas viaja como campo (n) y luego n pares
     * codigo|cantidad: peticion de largo variable pero verificable
     * (p.length debe ser exactamente 4 + 2n).
     *
     * El servidor NO confia en los calculos de la GUI: recarga cada
     * producto de la base de datos y congela precio y tarifa desde ahi.
     * La GUI solo dice QUE quiere vender; cuanto vale lo decide el
     * servidor (misma logica que un e-commerce serio: el precio nunca
     * viene del navegador).
     */
    private String procesarCrearFactura(String[] p, Sesion sesion) {
        if (p.length < 6 || (p.length - 4) % 2 != 0) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para CREAR_FACTURA";
        }
        String identCliente = p[2];
        int numLineas;
        try {
            numLineas = Integer.parseInt(p[3]);
        } catch (NumberFormatException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Número de líneas inválido";
        }
        if (numLineas <= 0 || p.length != 4 + numLineas * 2) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "La factura no tiene líneas válidas";
        }

        try {
            /*
             * Pares codigo->cantidad. LinkedHashMap conserva el orden en
             * que la caja agrego los productos y FUSIONA repetidos: si el
             * mismo codigo llega dos veces, las cantidades se suman (una
             * sola linea y un solo descuento de stock por producto).
             */
            Map<String, Integer> pedido = new LinkedHashMap<>();
            for (int i = 0; i < numLineas; i++) {
                String codigo = p[4 + i * 2];
                int cantidad = Integer.parseInt(p[5 + i * 2]);
                if (codigo.isEmpty() || cantidad <= 0) {
                    return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                            + "Línea inválida: cantidad debe ser positiva";
                }
                pedido.merge(codigo, cantidad, Integer::sum);
            }

            // Cliente y productos se releen de la BD: fuente de la verdad.
            Cliente cliente = null;
            for (Cliente c : ClienteDAO.listar()) {
                if (c.getIdentificacion().equals(identCliente)) {
                    cliente = c;
                    break;
                }
            }
            if (cliente == null) {
                return Protocolo.RSP_NO_ENCONTRADO + Protocolo.SEP_CAMPO
                        + identCliente;
            }

            Factura factura = new Factura("(pendiente)", cliente,
                                          sesion.getNombreUsuario());
            try (Connection con = BaseDatos.conectar()) {
                for (Map.Entry<String, Integer> linea : pedido.entrySet()) {
                    Producto producto = ProductoDAO.buscarPorCodigo(
                            con, linea.getKey());
                    if (producto == null) {
                        return Protocolo.RSP_NO_ENCONTRADO + Protocolo.SEP_CAMPO
                                + linea.getKey();
                    }
                    // agregarLinea congela precio y tarifa y pre-valida el
                    // stock leido; la validacion ATOMICA final ocurre en la
                    // transaccion (FacturaDAO.crear).
                    factura.agregarLinea(producto, linea.getValue());
                }
            }

            // Transaccion: stock + encabezado + lineas, todo o nada.
            FacturaDAO.crear(factura);

            // HU-05: comprobante fisico. exportarArchivo() es el metodo
            // plantilla de Documento; generarTexto() es el polimorfico.
            factura.exportarArchivo();
            log.accept("Factura " + factura.getNumero() + " emitida por '"
                    + sesion.getNombreUsuario() + "' -> "
                    + factura.getNumero() + ".txt");

            return Protocolo.RSP_OK
                    + Protocolo.SEP_CAMPO + factura.getNumero()
                    + Protocolo.SEP_CAMPO + factura.getSubtotal()
                    + Protocolo.SEP_CAMPO + factura.getTotalImpuestos()
                    + Protocolo.SEP_CAMPO + factura.getTotal();

        } catch (NumberFormatException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Cantidad no numérica en una línea";
        } catch (DatosInvalidosException e) {
            // Stock insuficiente o datos invalidos: la transaccion ya
            // revirtio todo; se informa el motivo de negocio a la caja.
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO + e.getMessage();
        } catch (IOException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "La factura se guardó pero no se pudo exportar el archivo: "
                    + e.getMessage();
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── CREAR_USUARIO|token|ident|nombreCompleto|usuario|contrasena|ROL ─
    /*
     * Solo ADMIN (verificado en el router). El hash+salt lo genera el
     * constructor de Usuario: la contrasena en claro nunca se persiste.
     * Los UNIQUE de identificacion y login detectan duplicados.
     */
    private String procesarCrearUsuario(String[] p) {
        if (p.length != 7) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para CREAR_USUARIO";
        }
        try {
            String ident = p[2], nombreCompleto = p[3],
                   nombreUsuario = p[4], contrasena = p[5];
            if (ident.isEmpty() || nombreCompleto.isEmpty()
                    || nombreUsuario.isEmpty() || contrasena.isEmpty()) {
                return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                        + "Todos los campos son obligatorios";
            }
            Rol rol = Rol.valueOf(p[6]);

            boolean insertado = UsuarioDAO.insertar(
                    new Usuario(ident, nombreCompleto, nombreUsuario,
                                contrasena, rol, true));
            return insertado
                    ? Protocolo.RSP_OK + Protocolo.SEP_CAMPO + nombreUsuario
                    : Protocolo.RSP_DUPLICADO + Protocolo.SEP_CAMPO + nombreUsuario;
        } catch (IllegalArgumentException e) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO + "Rol desconocido";
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── LISTAR_USUARIOS|token ───────────────────────────────────────────
    /*
     * Respuesta: OK;ident|nombreCompleto|usuario|ROL|activo;...
     * NUNCA se listan hash ni salt: la GUI no los necesita y todo dato
     * que viaja es dato que puede filtrarse (minimizacion de exposicion).
     */
    private String procesarListarUsuarios() {
        try {
            ArrayList<Usuario> usuarios = UsuarioDAO.listar();
            StringBuilder sb = new StringBuilder(Protocolo.RSP_OK);
            for (Usuario u : usuarios) {
                sb.append(Protocolo.SEP_REGISTRO)
                  .append(u.getIdentificacion()).append(Protocolo.SEP_CAMPO)
                  .append(u.getNombre()).append(Protocolo.SEP_CAMPO)
                  .append(u.getNombreUsuario()).append(Protocolo.SEP_CAMPO)
                  .append(u.getRol().name()).append(Protocolo.SEP_CAMPO)
                  .append(u.isActivo());
            }
            return sb.toString();
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    // ─── CAMBIAR_ESTADO_USUARIO|token|usuario|true/false ────────────────
    /*
     * Salvaguarda: no se puede desactivar al ULTIMO administrador activo
     * (el sistema quedaria sin nadie que pueda gestionarlo).
     * Al desactivar, se revocan de inmediato las sesiones abiertas de ese
     * usuario: el bloqueo aplica ya, no "cuando vuelva a entrar".
     */
    private String procesarCambiarEstadoUsuario(String[] p) {
        if (p.length != 4) {
            return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                    + "Formato inválido para CAMBIAR_ESTADO_USUARIO";
        }
        String nombreUsuario = p[2];
        boolean nuevoEstado = Boolean.parseBoolean(p[3]);
        try {
            Usuario objetivo = UsuarioDAO.buscarPorNombreUsuario(nombreUsuario);
            if (objetivo == null) {
                return Protocolo.RSP_NO_ENCONTRADO + Protocolo.SEP_CAMPO
                        + nombreUsuario;
            }
            if (!nuevoEstado && objetivo.getRol() == Rol.ADMIN
                    && objetivo.isActivo()
                    && UsuarioDAO.contarAdminsActivos() <= 1) {
                return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                        + "No se puede desactivar al último administrador activo";
            }
            UsuarioDAO.cambiarEstado(nombreUsuario, nuevoEstado);
            if (!nuevoEstado) {
                GestorSesiones.cerrarSesionesDe(nombreUsuario);
            }
            return Protocolo.RSP_OK + Protocolo.SEP_CAMPO + nombreUsuario;
        } catch (SQLException e) {
            return errorBD(e);
        }
    }

    /* Error de base de datos: se registra el detalle en la bitacora del
     * servidor, pero a la red viaja un mensaje generico (no se exponen
     * nombres de tablas ni SQL al cliente). */
    private String errorBD(SQLException e) {
        log.accept("ERROR de base de datos: " + e.getMessage());
        return Protocolo.RSP_ERROR + Protocolo.SEP_CAMPO
                + "Error de base de datos en el servidor";
    }

    /* Oculta secretos antes de escribir al log: contrasenas completas y
     * tokens truncados (8 chars bastan para correlacionar en la demo sin
     * regalar el token entero a quien lea la bitacora).
     * LOGIN|usuario|pass -> indice 2.
     * CREAR_USUARIO|token|ident|nombre|usuario|pass|ROL -> indice 5. */
    private String censurar(String peticion) {
        String[] p = peticion.split(Protocolo.SEP_CAMPO_REGEX, -1);
        if (p[0].equals(Protocolo.CMD_LOGIN) && p.length == 3) {
            p[2] = "*****";
        }
        if (p[0].equals(Protocolo.CMD_CREAR_USUARIO) && p.length == 7) {
            p[5] = "*****";
        }
        if (!p[0].equals(Protocolo.CMD_LOGIN) && p.length >= 2
                && p[1].length() > 8) {
            p[1] = p[1].substring(0, 8) + "…";
        }
        return String.join(Protocolo.SEP_CAMPO, p);
    }

    /* Acorta listados largos en el log. */
    private String resumir(String respuesta) {
        return respuesta.length() > 120
                ? respuesta.substring(0, 120) + "... [" + respuesta.length() + " chars]"
                : respuesta;
    }
}

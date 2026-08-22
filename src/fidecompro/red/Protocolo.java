package fidecompro.red;

/*
 * PROTOCOLO DE APLICACION (version final, con sesiones)
 *
 * Peticiones (cliente -> servidor):
 *   LOGIN|usuario|contraseña
 *   LOGOUT|token
 *   CREAR_CLIENTE|token|identificación|nombre|telefono|correo|dirección
 *   EDITAR_CLIENTE|token|identificación|nombre|telefono|correo|dirección
 *   LISTAR_CLIENTES|token
 *   CREAR_PRODUCTO|token|codigo|nombre|precioBase|stock|TIPO_IMPUESTO
 *   EDITAR_PRODUCTO|token|codigo|nombre|precioBase|stock|TIPO_IMPUESTO
 *   LISTAR_PRODUCTOS|token
 *   CREAR_USUARIO|token|identificación|nombreCompleto|usuario|contraseña|ROL
 *   LISTAR_USUARIOS|token
 *   CAMBIAR_ESTADO_USUARIO|token|usuario|true/false
 *   CREAR_FACTURA|token|identCliente|n|codigo1|cantidad1|...|codigoN|cantidadN
 *       (n = cantidad de lineas; luego n pares codigo|cantidad)
 *
 * Respuestas (servidor -> cliente):
 *   OK|dato...                       exito; LOGIN: OK|nombre|ROL|token
 *                                    CREAR_FACTURA: OK|numero|subtotal|impuestos|total
 *   OK;registro;registro;...         exito de un listado: registros
 *                                    separados por ';' y campos por '|'
 *   DENEGADO                         credenciales invalidas, usuario
 *                                    inactivo, token invalido o rol sin
 *                                    privilegios para el comando
 *   DUPLICADO|identificador          ya existe ese registro
 *   NO_ENCONTRADO|identificador      el registro no existe
 *   ERROR|detalle                    peticion invalida o fallo interno
 *
 * SESIONES: todo comando excepto LOGIN lleva el token como SEGUNDO campo.
 * El servidor lo canjea por la sesion (usuario + rol) que guarda en SU
 * memoria: el cliente nunca declara su rol, lo declara el servidor.
 * Principio rector: nunca confiar en lo que afirma el cliente.
 *
 * Dos separadores: '|' entre CAMPOS y ';' entre REGISTROS de un listado.
 * Consecuencia: ningun dato de negocio puede contener '|' ni ';'
 * (se valida en GUI y en servidor). Es la misma leccion de los lenguajes
 * de inyeccion: si un caracter es sintaxis, no puede ser dato.
 *
 * Puerto 5001 (Fideflix usa el 5000): dos servidores no pueden compartir
 * puerto en la misma maquina, y asi ambos proyectos pueden convivir.
 *
 * ADVERTENCIA DE SEGURIDAD: el canal va en texto plano; en produccion se
 * usaria TLS. La contrasena viaja en claro por el socket aunque se
 * almacene hasheada; TLS resolveria el tramo de red (OWASP ASVS cap. 9).
 */
public final class Protocolo {

    public static final String HOST = "localhost";
    public static final int PUERTO = 5001;

    public static final String SEP_CAMPO = "|";
    public static final String SEP_CAMPO_REGEX = "\\|";
    public static final String SEP_REGISTRO = ";";

    // ─── Comandos ────────────────────────────────────────────────────────
    public static final String CMD_LOGIN            = "LOGIN";
    public static final String CMD_LOGOUT           = "LOGOUT";
    public static final String CMD_CREAR_CLIENTE    = "CREAR_CLIENTE";
    public static final String CMD_EDITAR_CLIENTE   = "EDITAR_CLIENTE";
    public static final String CMD_LISTAR_CLIENTES  = "LISTAR_CLIENTES";
    public static final String CMD_CREAR_PRODUCTO   = "CREAR_PRODUCTO";
    public static final String CMD_EDITAR_PRODUCTO  = "EDITAR_PRODUCTO";
    public static final String CMD_LISTAR_PRODUCTOS = "LISTAR_PRODUCTOS";
    public static final String CMD_CREAR_FACTURA    = "CREAR_FACTURA";
    /* Gestion de usuarios: ahora el SERVIDOR exige rol ADMIN via sesion,
     * no solo la GUI (pendiente del avance 2, cerrado en este avance). */
    public static final String CMD_CREAR_USUARIO         = "CREAR_USUARIO";
    public static final String CMD_LISTAR_USUARIOS       = "LISTAR_USUARIOS";
    public static final String CMD_CAMBIAR_ESTADO_USUARIO = "CAMBIAR_ESTADO_USUARIO";

    // ─── Codigos de respuesta ────────────────────────────────────────────
    public static final String RSP_OK            = "OK";
    public static final String RSP_DENEGADO      = "DENEGADO";
    public static final String RSP_DUPLICADO     = "DUPLICADO";
    public static final String RSP_NO_ENCONTRADO = "NO_ENCONTRADO";
    public static final String RSP_ERROR         = "ERROR";

    private Protocolo() {
    }

    /* Valida que un dato de negocio no contenga caracteres reservados
     * del protocolo. Se usa tanto en el cliente como en el servidor
     * (defensa en profundidad: nunca confiar solo en la validacion del
     * lado cliente). */
    public static boolean campoValido(String campo) {
        return campo != null && !campo.contains(SEP_CAMPO)
                && !campo.contains(SEP_REGISTRO);
    }
}

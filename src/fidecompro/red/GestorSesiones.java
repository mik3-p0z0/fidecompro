package fidecompro.red;

import fidecompro.logica.Rol;
import java.security.SecureRandom;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/*
 * REGISTRO DE SESIONES del lado servidor (cierra el pendiente declarado
 * en el avance anterior: "la restriccion por rol requiere sesiones
 * autenticadas").
 *
 * ¿Por que un token y no reenviar usuario/contrasena en cada comando?
 * Porque la credencial viajaria por la red una y otra vez, y porque el
 * cliente podria MENTIR sobre su rol. Con el token, el rol vive SOLO en
 * la memoria del servidor: el cliente presenta un identificador opaco y
 * el servidor decide que privilegios tiene. Nunca confiar en el cliente.
 *
 * ConcurrentHashMap y no HashMap: N HiloCliente consultan y modifican
 * este mapa en paralelo; esta estructura es segura entre hilos sin
 * necesidad de candados propios.
 *
 * El token se genera con SecureRandom (128 bits): impredecible, no
 * adivinable por fuerza bruta durante una demo ni mucho despues.
 */
public final class GestorSesiones {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<String, Sesion> SESIONES = new ConcurrentHashMap<>();

    private GestorSesiones() {
    }

    /* Emite una sesion nueva para un login exitoso y devuelve su token. */
    public static Sesion abrir(String nombreUsuario, String nombreCompleto,
                               Rol rol) {
        byte[] bytes = new byte[16]; // 128 bits de aleatoriedad
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        Sesion sesion = new Sesion(sb.toString(), nombreUsuario,
                                   nombreCompleto, rol);
        SESIONES.put(sesion.getToken(), sesion);
        return sesion;
    }

    /* Sesion asociada a un token, o null si no existe (token invalido,
     * sesion cerrada o servidor reiniciado). */
    public static Sesion obtener(String token) {
        return token == null ? null : SESIONES.get(token);
    }

    public static void cerrar(String token) {
        if (token != null) {
            SESIONES.remove(token);
        }
    }

    /*
     * Revoca TODAS las sesiones de un usuario. Se invoca al desactivarlo:
     * un usuario desactivado no debe seguir operando con una sesion que
     * abrio antes (revocacion inmediata, no "hasta que vuelva a entrar").
     */
    public static void cerrarSesionesDe(String nombreUsuario) {
        Iterator<Map.Entry<String, Sesion>> it = SESIONES.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().getNombreUsuario().equals(nombreUsuario)) {
                it.remove();
            }
        }
    }
}

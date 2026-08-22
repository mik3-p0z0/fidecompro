package fidecompro.red;

import fidecompro.logica.Rol;

/*
 * SESION AUTENTICADA: quien es el operador detras de un token.
 *
 * La misma clase sirve a los dos lados de la red:
 *   - El SERVIDOR guarda una Sesion por token emitido (GestorSesiones)
 *     y la consulta para decidir si un comando esta permitido.
 *   - El CLIENTE (las ventanas Swing) guarda su Sesion tras el login y
 *     adjunta el token a cada peticion.
 *
 * Inmutable a proposito: una sesion no cambia de dueño ni de rol; si el
 * rol de un usuario cambiara, lo correcto es cerrar sesion y volver a
 * entrar (asi el privilegio nunca se hereda de memoria vieja).
 */
public final class Sesion {

    private final String token;
    private final String nombreUsuario;   // login, p.ej. "JSalas"
    private final String nombreCompleto;
    private final Rol rol;

    public Sesion(String token, String nombreUsuario,
                  String nombreCompleto, Rol rol) {
        this.token = token;
        this.nombreUsuario = nombreUsuario;
        this.nombreCompleto = nombreCompleto;
        this.rol = rol;
    }

    public String getToken() {
        return token;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public String getNombreCompleto() {
        return nombreCompleto;
    }

    public Rol getRol() {
        return rol;
    }

    public boolean esAdmin() {
        return rol == Rol.ADMIN;
    }
}

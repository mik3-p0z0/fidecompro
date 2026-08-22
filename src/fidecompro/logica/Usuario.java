package fidecompro.logica;

import fidecompro.seguridad.Hasher;

/*
 * Usuario del sistema (operador). Segunda hija de Persona.
 *
 * SEGURIDAD (HU-01):
 *    NUNCA se guarda
 *     la contrasena en texto plano. Se guarda:
 *   - salt: bytes aleatorios unicos por usuario (en hexadecimal).
 *   - hashContrasena: SHA-256(salt + contrasena) en hexadecimal.
 *
 * ¿Por que el salt? Sin el, dos usuarios con la misma contrasena tendrian
 * el mismo hash, y un atacante con una tabla precalculada (rainbow table)
 * rompe todos de una vez. El salt hace cada hash unico aunque las
 * contrasenas se repitan.
 *
 */
public class Usuario extends Persona {

    private static final long serialVersionUID = 1L;

    private String nombreUsuario;   // login, p.ej. "JSalas"
    private String hashContrasena;  // SHA-256(salt+contrasena) en hex
    private String salt;            // bytes aleatorios en hex
    private boolean activo;         // solo los activos pueden ingresar (HU-01)
    private Rol rol;                // ADMIN edita y gestiona; CAJERO consulta

    /*
     * El constructor recibe la contrasena en texto plano una unica vez, genera
     * el salt y guarda solo el hash. La contrasena en texto plano no se almacena
     * en ningun atributo: muere con el parametro.
     */
    public Usuario(String identificacion, String nombreCompleto,
                   String nombreUsuario, String contrasena,
                   Rol rol, boolean activo) {
        super(identificacion, nombreCompleto);
        this.nombreUsuario = nombreUsuario;
        this.salt = Hasher.generarSalt();
        this.hashContrasena = Hasher.hash(this.salt, contrasena);
        this.rol = rol;
        this.activo = activo;
    }

    /*
     * FABRICA para reconstruir un usuario que YA existe en la base de
     * datos: el hash y el salt vienen tal cual de la tabla, no se
     * recalculan (la contrasena en claro no existe en ese momento).
     */
    public static Usuario desdeBaseDatos(String identificacion,
                                         String nombreCompleto,
                                         String nombreUsuario,
                                         String hashContrasena, String salt,
                                         Rol rol, boolean activo) {
        Usuario u = new Usuario(identificacion, nombreCompleto,
                                nombreUsuario, "", rol, activo);
        u.hashContrasena = hashContrasena;
        u.salt = salt;
        return u;
    }

    /* Getters usados SOLO por la capa de persistencia para guardar el
     * usuario. El hash y el salt jamas viajan por el socket. */
    public String getHashContrasena() {
        return hashContrasena;
    }

    public String getSalt() {
        return salt;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public Rol getRol() {
        return rol != null ? rol : Rol.CAJERO;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    /*
     * Verificacion de login: se rehace el hash con el salt guardado y la
     * contrasena que llego, y se compara con el hash almacenado. En ningun
     * momento se "desencripta" nada: un hash no se revierte, se recalcula.
     */
    public boolean verificarContrasena(String contrasena) {
        return hashContrasena.equals(Hasher.hash(salt, contrasena));
    }

    /* POLIMORFISMO: version de Usuario del metodo abstracto del padre. */
    @Override
    public String descripcion() {
        return rol + ": " + getNombre() + " (usuario: " + nombreUsuario + ")"
                + (activo ? " [activo]" : " [inactivo]");
    }

    @Override
    public String toString() {
        return descripcion();
    }
}

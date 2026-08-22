package fidecompro.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/*
 * Utilitario de hashing de contrasenas: SHA-256 + salt aleatorio.
 *
 * - HASH: funcion de un solo sentido. De la contrasena se obtiene el hash,
 *   pero del hash NO se puede recuperar la contrasena. Verificar un login
 *   es RECALCULAR el hash y comparar, nunca "desencriptar".
 * - SALT: bytes aleatorios unicos por usuario que se concatenan a la
 *   contrasena antes de hashear. Evita que dos contrasenas iguales
 *   produzcan el mismo hash y anula las tablas precalculadas (rainbow).
 * - SecureRandom (no Random): generador criptograficamente seguro; Random
 *   es predecible si se conoce la semilla.
 */
public final class Hasher {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int BYTES_SALT = 16; // 128 bits

    private Hasher() {
    }

    /* Genera un salt aleatorio y lo devuelve en hexadecimal. */
    public static String generarSalt() {
        byte[] salt = new byte[BYTES_SALT];
        RANDOM.nextBytes(salt);
        return aHex(salt);
    }

    /* hash = SHA-256(salt + contrasena), en hexadecimal. */
    public static String hash(String saltHex, String contrasena) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(saltHex.getBytes(StandardCharsets.UTF_8));
            byte[] digest = md.digest(contrasena.getBytes(StandardCharsets.UTF_8));
            return aHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 existe en toda JVM moderna; si falta, es un entorno roto.
            throw new IllegalStateException("SHA-256 no disponible en esta JVM", e);
        }
    }

    /* Convierte bytes a su representacion hexadecimal (2 chars por byte). */
    private static String aHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}

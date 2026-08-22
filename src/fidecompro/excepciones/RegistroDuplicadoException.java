package fidecompro.excepciones;

/*
 * EXCEPCION PERSONALIZADA para intentos de registrar una entidad cuyo
 * identificador de negocio ya existe (cedula de cliente, codigo de
 * producto, nombre de usuario).
 *
 * Tener una excepcion especifica (y no un boolean o un mensaje generico)
 * permite al servidor mapearla a su codigo de respuesta DUPLICADO del
 * protocolo, y a la GUI mostrar el aviso correcto sin adivinar.
 */
public class RegistroDuplicadoException extends Exception {

    public RegistroDuplicadoException(String mensaje) {
        super(mensaje);
    }
}

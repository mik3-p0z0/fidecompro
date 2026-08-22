package fidecompro.excepciones;

/*
 * EXCEPCION PERSONALIZADA (checked) para violaciones de reglas de negocio:
 * precio negativo, stock insuficiente, campos invalidos, etc.
 *
 * ¿Por que checked (extends Exception y no RuntimeException)? Porque una
 * regla de negocio violada es un caso ESPERABLE que quien llama esta
 * obligado a manejar (mostrar el mensaje al operador), no un bug del
 * programador. El compilador fuerza el try/catch: nadie puede "olvidarse"
 * de manejar el caso.
 */
public class DatosInvalidosException extends Exception {

    public DatosInvalidosException(String mensaje) {
        super(mensaje);
    }
}

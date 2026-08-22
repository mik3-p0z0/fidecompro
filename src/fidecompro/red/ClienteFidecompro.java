package fidecompro.red;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/*
 * LADO CLIENTE de la comunicacion: conexion por peticion.
 *   abrir socket -> enviar 1 linea -> leer 1 linea -> cerrar.
 *
 * Las ventanas de Fidecompro NUNCA tocan la base de datos: toda
 * operacion pasa por aqui hacia el servidor, que es el unico dueño
 * del estado (single writer).
 */
public final class ClienteFidecompro {

    /* Timeouts: sin ellos, un servidor caido congelaria la GUI. */
    private static final int TIMEOUT_MS = 5000;

    private ClienteFidecompro() {
    }

    public static String enviarPeticion(String peticion) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(Protocolo.HOST, Protocolo.PUERTO),
                           TIMEOUT_MS);
            socket.setSoTimeout(TIMEOUT_MS);

            PrintWriter salida = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(),
                                           StandardCharsets.UTF_8), true);
            BufferedReader entrada = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(),
                                          StandardCharsets.UTF_8));

            salida.println(peticion);
            String respuesta = entrada.readLine();
            if (respuesta == null) {
                throw new IOException("El servidor cerró la conexión sin responder.");
            }
            return respuesta;
        }
    }
}

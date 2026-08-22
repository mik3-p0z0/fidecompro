package fidecompro;

import fidecompro.interfaz.VentanaLanzador;
import fidecompro.interfaz.VentanaServidor;

/*
 * PUNTO DE ENTRADA al programa (version final).
 *
 *   1. Se abre la VentanaServidor, que verifica la conexion con MySQL
 *      (base de datos fidecompro), AUTO-INICIA la escucha en el puerto
 *      5001 y siembra el usuario inicial admin/admin123 si la tabla de
 *      usuarios esta vacia.
 *   2. Se abre la VentanaLanzador: cada clic pone una caja independiente
 *      en linea para demostrar varias cajas concurrentes contra el mismo
 *      servidor.
 *
 * Requisitos previos: MySQL en ejecucion y db/schema.sql aplicado.
 */
public class Main {

    public static void main(String[] args) {
        // Toda creacion de ventanas Swing va en el EDT.
        java.awt.EventQueue.invokeLater(() -> {
            new VentanaServidor().setVisible(true);
            new VentanaLanzador().setVisible(true);
        });
    }
}

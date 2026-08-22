package fidecompro.logica;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.Serializable;
import java.time.LocalDateTime;

/*
 * JERARQUIA 2 (herencia): Documento es la base ABSTRACTA de todo
 * comprobante emitido por el sistema. Hoy su unica hija es Factura;
 * el diseno deja la puerta abierta a Cotizacion o NotaCredito sin tocar
 * el codigo de exportacion.
 *
 * POLIMORFISMO + PATRON "PLANTILLA": exportarArchivo() (concreto, comun a
 * todos los documentos) llama a generarTexto() (abstracto, cada hija lo
 * define). El padre define el ESQUELETO del proceso y delega el contenido:
 * cuando exista NotaCredito, exportarla no requerira ni una linea nueva
 * de logica de archivos.
 */
public abstract class Documento implements Serializable {

    private static final long serialVersionUID = 1L;

    private String numero;          // p.ej. F-000125, unico y consecutivo
    private LocalDateTime fecha;

    protected Documento(String numero) {
        this.numero = numero;
        this.fecha = LocalDateTime.now();
    }

    public String getNumero() {
        return numero;
    }

    /*
     * El numero definitivo lo emite la BASE DE DATOS (AUTO_INCREMENT
     * dentro de la transaccion): unico y consecutivo garantizado por el
     * motor, sin contadores manuales. La capa de persistencia lo asigna
     * aqui cuando la transaccion se confirma.
     */
    public void asignarNumero(String numero) {
        this.numero = numero;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    /* Cada tipo de documento define COMO se ve su texto. */
    public abstract String generarTexto();

    /*
     * Exporta el documento a un archivo de texto (HU-05).
     * El archivo se nombra con el numero del documento para no
     * sobrescribir comprobantes anteriores (criterio de aceptacion).
     * try-with-resources: cierre garantizado del archivo.
     */
    public void exportarArchivo() throws IOException {
        String nombreArchivo = numero + ".txt";
        try (PrintWriter salida = new PrintWriter(new FileWriter(nombreArchivo))) {
            salida.print(generarTexto()); // enlace dinamico: version de la hija
        }
    }
}

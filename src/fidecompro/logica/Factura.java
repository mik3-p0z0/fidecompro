package fidecompro.logica;

import fidecompro.excepciones.DatosInvalidosException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

/*
 * Factura HEREDA de Documento: recibe numero y fecha del padre y aporta
 * el contenido comercial (cliente, lineas, totales).
 *
 * COLECCIONES: la factura es una composicion de LineaFactura guardadas
 * en un ArrayList.
 *
 * POLIMORFISMO: implementa generarTexto() con el formato del comprobante definido.
 *  Documento.exportarArchivo() lo invoca sin
 * saber que es una factura.
 *
 * (La GUI de facturacion llega con la HU-04; la clase queda lista y
 * probada desde ya porque el dominio no depende de la interfaz.)
 */
public class Factura extends Documento {

    private static final long serialVersionUID = 1L;

    private final Cliente cliente;
    private final String nombreCajero;
    private final ArrayList<LineaFactura> lineas = new ArrayList<>();

    public Factura(String numero, Cliente cliente, String nombreCajero) {
        super(numero);
        this.cliente = cliente;
        this.nombreCajero = nombreCajero;
    }

    /*
     * Agrega una linea validando stock (criterio HU-04: "no permite
     * agregar un producto sin stock suficiente"). El descuento real de
     * stock lo hara el SERVIDOR al confirmar (HU-06), en zona sincronizada.
     */
    public void agregarLinea(Producto producto, int cantidad)
            throws DatosInvalidosException {
        if (!producto.hayStock(cantidad)) {
            throw new DatosInvalidosException(
                    "Stock insuficiente de '" + producto.getNombre() + "'.");
        }
        lineas.add(new LineaFactura(producto, cantidad));
    }

    public ArrayList<LineaFactura> getLineas() {
        return lineas;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public String getNombreCajero() {
        return nombreCajero;
    }

    public double getSubtotal() {
        double s = 0;
        for (LineaFactura l : lineas) {
            s += l.getSubtotalLinea();
        }
        return s;
    }

    public double getTotalImpuestos() {
        double s = 0;
        for (LineaFactura l : lineas) {
            s += l.getImpuestoLinea();
        }
        return s;
    }

    public double getTotal() {
        return getSubtotal() + getTotalImpuestos();
    }

    /*
     * Version polimorfica del comprobante fisico, con el desglose del
     * prototipo.
     */
    @Override
    public String generarTexto() {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        StringBuilder sb = new StringBuilder();
        String sep = "====================================================\n";
        String linea = "----------------------------------------------------\n";

        sb.append(sep);
        sb.append("              FIDECOMPRO  -  FACTURA\n");
        sb.append(sep);
        sb.append("Factura N°: ").append(getNumero()).append('\n');
        sb.append("Fecha:      ").append(getFecha().format(fmt)).append('\n');
        sb.append("Cajero:     ").append(nombreCajero).append('\n');
        sb.append(linea);
        sb.append("Cliente:    ").append(cliente.getNombre()).append('\n');
        sb.append("Cédula:     ").append(cliente.getIdentificacion()).append('\n');
        sb.append(linea);
        sb.append(String.format("%4s %-22s %10s %5s %10s%n",
                "Cant", "Producto", "P.Unit", "Imp.", "Subtotal"));
        for (LineaFactura l : lineas) {
            sb.append(String.format("%4d %-22s %10.0f %4.0f%% %10.0f%n",
                    l.getCantidad(), l.getNombreProducto(), l.getPrecioUnitario(),
                    l.getTarifaImpuesto() * 100, l.getSubtotalLinea()));
        }
        sb.append(linea);
        sb.append(String.format("Subtotal:  %38.0f%n", getSubtotal()));
        sb.append(String.format("Impuestos: %38.0f%n", getTotalImpuestos()));
        sb.append(String.format("TOTAL:     %38.0f%n", getTotal()));
        sb.append(sep);
        sb.append("            Gracias por su compra\n");
        return sb.toString();
    }
}

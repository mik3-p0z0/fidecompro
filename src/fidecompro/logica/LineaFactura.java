package fidecompro.logica;

import java.io.Serializable;

/*
 * Una linea de la factura: producto + cantidad, con el precio unitario
 * CONGELADO al momento de la venta.
 *
 * ¿Por que congelar el precio y no consultar el Producto cada vez?
 * Porque una factura es una foto historica: si mañana el arroz sube de
 * precio, las facturas de ayer no pueden cambiar retroactivamente.
 * Se copian precio y tarifa al crear la linea.
 */
public class LineaFactura implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String codigoProducto;
    private final String nombreProducto;
    private final int cantidad;
    private final double precioUnitario;   // congelado
    private final double tarifaImpuesto;   // congelada (0.01 / 0.13 / 0.02)

    public LineaFactura(Producto producto, int cantidad) {
        this.codigoProducto = producto.getCodigo();
        this.nombreProducto = producto.getNombre();
        this.cantidad = cantidad;
        this.precioUnitario = producto.getPrecioBase();
        this.tarifaImpuesto = producto.getTipoImpuesto().getTarifa();
    }

    public String getCodigoProducto() {
        return codigoProducto;
    }

    public String getNombreProducto() {
        return nombreProducto;
    }

    public int getCantidad() {
        return cantidad;
    }

    public double getPrecioUnitario() {
        return precioUnitario;
    }

    public double getTarifaImpuesto() {
        return tarifaImpuesto;
    }

    public double getSubtotalLinea() {
        return precioUnitario * cantidad;
    }

    public double getImpuestoLinea() {
        return getSubtotalLinea() * tarifaImpuesto;
    }
}

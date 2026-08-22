package fidecompro.logica;

import fidecompro.excepciones.DatosInvalidosException;
import java.io.Serializable;

/*
 * Producto del inventario (HU-03). Clase concreta segun el diagrama,
 *  su tratamiento fiscal se delega al enum TipoImpuesto.
 *
 * Las validaciones de negocio (precio/stock no negativos) viven AQUI y no
 * solo en la GUI: la regla del avance 1 dice "el sistema rechaza precios o
 * stock negativos", y el guardian de una regla de negocio debe ser el
 * dominio, porque a la GUI se le puede esquivar (p.ej. una peticion de
 * socket mal formada). Mismo principio que validar en servidor y no solo
 * en el navegador.
 */
public class Producto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String codigo;        // identificador de negocio, p.ej. 111111
    private String nombre;
    private double precioBase;    // precio sin impuesto
    private int stock;
    private TipoImpuesto tipoImpuesto;

    public Producto(String codigo, String nombre, double precioBase,
                    int stock, TipoImpuesto tipoImpuesto)
            throws DatosInvalidosException {
        if (precioBase < 0) {
            throw new DatosInvalidosException("El precio no puede ser negativo.");
        }
        if (stock < 0) {
            throw new DatosInvalidosException("El stock no puede ser negativo.");
        }
        this.codigo = codigo;
        this.nombre = nombre;
        this.precioBase = precioBase;
        this.stock = stock;
        this.tipoImpuesto = tipoImpuesto;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public double getPrecioBase() {
        return precioBase;
    }

    public int getStock() {
        return stock;
    }

    public TipoImpuesto getTipoImpuesto() {
        return tipoImpuesto;
    }

    /* Monto del impuesto por unidad: el enum aporta la tarifa. */
    public double calcularImpuesto() {
        return precioBase * tipoImpuesto.getTarifa();
    }

    public double getPrecioConImpuesto() {
        return precioBase + calcularImpuesto();
    }

    public boolean hayStock(int cantidad) {
        return cantidad > 0 && stock >= cantidad;
    }

    /*
     * Descuenta stock validando la regla de negocio. Sera la pieza central
     * de la HU-06 (control de inventario concurrente) cuando se facture:
     * el servidor la invocara dentro de una zona sincronizada.
     */
    public void descontarStock(int cantidad) throws DatosInvalidosException {
        if (!hayStock(cantidad)) {
            throw new DatosInvalidosException(
                    "Stock insuficiente de '" + nombre + "': hay " + stock
                    + ", se pidieron " + cantidad + ".");
        }
        this.stock -= cantidad;
    }

    /* Igualdad por codigo: el inventario no admite codigos repetidos. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        return this.codigo.equals(((Producto) o).codigo);
    }

    @Override
    public int hashCode() {
        return codigo.hashCode();
    }

    @Override
    public String toString() {
        return codigo + " - " + nombre + " | Precio: " + precioBase
                + " | Stock: " + stock + " | " + tipoImpuesto;
    }
}

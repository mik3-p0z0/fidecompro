package fidecompro.logica;

/*
 * Enumerado de tratamiento fiscal:
 * los tipos solo difieren en la TARIFA, asi que un enum con atributo es
 * mas apropiado que una jerarquia de herencia. La herencia del proyecto
 * vive donde si aporta: Persona->Cliente/Usuario y Documento->Factura.
 *
 * Un enum en Java es una clase con instancias fijas y conocidas: cada
 * constante puede llevar datos (la tarifa) y metodos.
 */
public enum TipoImpuesto {

    CANASTA_BASICA("Canasta básica", 0.01),
    GRAVADO("Gravado", 0.13),
    MEDICAMENTO("Medicamento", 0.02);

    private final String etiqueta;
    private final double tarifa;

    /* Constructor de enum: SIEMPRE privado; lo invoca cada constante. */
    TipoImpuesto(String etiqueta, double tarifa) {
        this.etiqueta = etiqueta;
        this.tarifa = tarifa;
    }

    public double getTarifa() {
        return tarifa;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /* Texto para el JComboBox de la GUI: "Canasta básica (1%)". */
    @Override
    public String toString() {
        return etiqueta + " (" + Math.round(tarifa * 100) + "%)";
    }
}

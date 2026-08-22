package fidecompro.logica;

/*
 * Cliente HEREDA de Persona, recibe identificacion y nombre de
 * la clase padre y agrega lo propio del negocio, contacto para facturarle.
 * (HU-02: registrar cliente con identificacion, nombre y contacto.)
 */
public class Cliente extends Persona {

    private static final long serialVersionUID = 1L;

    private String telefono;
    private String correo;
    private String direccion;

    public Cliente(String identificacion, String nombre,
                   String telefono, String correo, String direccion) {
        // super(...) invoca al constructor del padre: inicializa la parte
        // "Persona" del objeto antes de inicializar la parte "Cliente".
        super(identificacion, nombre);
        this.telefono = telefono;
        this.correo = correo;
        this.direccion = direccion;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    /*
     * POLIMORFISMO: implementacion PROPIA del metodo abstracto del padre.
     * Si tengo un ArrayList<Persona> mezclado y recorro llamando
     * p.descripcion(), los Cliente responden con esta version.
     */
    @Override
    public String descripcion() {
        return "Cliente: " + getNombre() + " (" + getIdentificacion() + ")"
                + " | Tel: " + telefono + " | " + correo;
    }

    @Override
    public String toString() {
        return descripcion();
    }
}

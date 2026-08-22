package fidecompro.logica;

/*
 * Rol del operador dentro del sistema. En este avance final el rol se
 * aplica EN EL SERVIDOR via la sesion autenticada (no solo en la GUI):
 *   ADMIN  -> edita clientes/inventario y gestiona usuarios (cajeros).
 *   CAJERO -> consulta el catalogo y factura.
 * En la base de datos es un ENUM('ADMIN','CAJERO') en la tabla usuarios.
 */
public enum Rol {

    ADMIN("Administrador"),
    CAJERO("Cajero");

    private final String etiqueta;

    Rol(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}

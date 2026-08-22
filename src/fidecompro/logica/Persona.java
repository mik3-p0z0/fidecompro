package fidecompro.logica;

import java.io.Serializable;

/*
 * JERARQUIA 1 (herencia): Persona es la clase base ABSTRACTA de todo actor
 * humano del sistema. Cliente y Usuario heredan de ella.
 *
 * ¿Por que abstracta? Porque en Fidecompro nunca existe una "persona a
 * secas": o es un cliente al que se le factura, o es un usuario que opera
 * el sistema. La clase abstracta captura lo COMUN (identificacion, nombre)
 * y prohibe instanciarla directamente (new Persona(...) no compila).
 *
 * POLIMORFISMO: el metodo abstracto descripcion() obliga a cada hija a
 * definir su propia version. Una misma llamada p.descripcion() ejecuta
 * codigo distinto segun el tipo REAL del objeto en tiempo de ejecucion
 * (enlace dinamico / dynamic dispatch).
 *
 * Serializable se conserva por compatibilidad del dominio (las clases
 * viajaron serializadas en avances previos); hoy la persistencia real
 * es la base de datos MySQL via los DAO.
 */
public abstract class Persona implements Serializable {

    private static final long serialVersionUID = 1L;

    /* Identificador de negocio: cedula fisica/juridica para Cliente,
     * y tambien identifica al Usuario como persona. */
    private String identificacion;
    private String nombre;

    protected Persona(String identificacion, String nombre) {
        this.identificacion = identificacion;
        this.nombre = nombre;
    }

    public String getIdentificacion() {
        return identificacion;
    }

    public void setIdentificacion(String identificacion) {
        this.identificacion = identificacion;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    /*
     * Metodo ABSTRACTO: no tiene cuerpo aqui; cada subclase esta OBLIGADA
     * a implementarlo. Es el gancho polimorfico de la jerarquia.
     */
    public abstract String descripcion();

    /*
     * equals()/hashCode() por identificacion: dos personas son "la misma"
     * si comparten identificacion, sin importar la referencia en memoria.
     * Esto hace que ArrayList.contains()/remove() detecten duplicados.
     * getClass() != o.getClass() evita que un Cliente y un Usuario con la
     * misma cedula se consideren iguales entre si.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Persona otra = (Persona) o;
        return this.identificacion.equals(otra.identificacion);
    }

    @Override
    public int hashCode() {
        return identificacion.hashCode();
    }
}

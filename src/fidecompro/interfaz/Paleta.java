package fidecompro.interfaz;

import java.awt.Color;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/*
 * PALETA DE COLORES
 * Centralizarla en una clase evita repetir codigos hex en cada ventana y garantiza que
 * la GUI sea "fiel al prototipo".
 *
 * new Color(0x2E7D5B) interpreta el entero hexadecimal como RGB,
 * exactamente los valores de la tabla del documento.
 */
public final class Paleta {

    public static final Color PRIMARIO        = new Color(0x2E7D5B); // verde
    public static final Color ACENTO          = new Color(0xE0982E); // ambar
    public static final Color FONDO           = new Color(0xFBF6EE); // crema
    public static final Color SUPERFICIE      = new Color(0xFFFFFF); // blanco
    public static final Color BORDE           = new Color(0xE6DBC7);
    public static final Color TEXTO           = new Color(0x2A2620);
    public static final Color TEXTO_SECUNDARIO = new Color(0x6B6358);
    public static final Color EXITO           = new Color(0x3B8C4E);
    public static final Color ALERTA          = new Color(0xB5462F);

    public static final Font FUENTE_TITULO   = new Font("Arial", Font.BOLD, 18);
    public static final Font FUENTE_NORMAL   = new Font("Arial", Font.PLAIN, 14);
    public static final Font FUENTE_ETIQUETA = new Font("Arial", Font.BOLD, 13);

    private Paleta() {
    }

    /* Barra verde de titulo */
    public static JPanel crearBarraTitulo(String texto) {
        JPanel barra = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 12, 8));
        barra.setBackground(PRIMARIO);
        JLabel lbl = new JLabel(texto);
        lbl.setFont(FUENTE_TITULO);
        lbl.setForeground(SUPERFICIE);
        barra.add(lbl);
        return barra;
    }

    /* Boton primario verde. */
    public static void estiloPrimario(JButton b) {
        b.setBackground(PRIMARIO);
        b.setForeground(SUPERFICIE);
        b.setFont(FUENTE_ETIQUETA);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));
    }

    /* Boton de acento ambar "Generar factura". */
    public static void estiloAcento(JButton b) {
        b.setBackground(ACENTO);
        b.setForeground(TEXTO);
        b.setFont(FUENTE_ETIQUETA);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));
    }

    /* Boton secundario (borde, fondo claro), para "Limpiar". */
    public static void estiloSecundario(JButton b) {
        b.setBackground(SUPERFICIE);
        b.setForeground(TEXTO);
        b.setFont(FUENTE_ETIQUETA);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createLineBorder(BORDE, 2));
    }
}

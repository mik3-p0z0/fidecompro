package fidecompro.interfaz;

import java.awt.FlowLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;

/*
 * Lanzador de Usuarios : cada clic abre una VentanaInicioSesion
 * independiente. Permite demostrar N usuarios simultaneos contra el mismo
 * servidor (el punto de multihilos) sin volver a ejecutar el programa.
 *
 * Es un JFrame y no un JOptionPane en bucle porque el dialogo es MODAL:
 * bloquearia la interaccion con los usuarios ya logeados.
 */
public class VentanaLanzador extends JFrame {

    private int contadorUsuarios = 0;
    private final JLabel lblContador = new JLabel("Usuarios en línea: 0");

    public VentanaLanzador() {
        super("Fidecompro - Usuarios Simultaneos");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new FlowLayout(FlowLayout.CENTER, 20, 15));
        getContentPane().setBackground(Paleta.FONDO);

        JLabel instruccion = new JLabel(
                "El servidor ya está en ejecución. :");
        instruccion.setFont(Paleta.FUENTE_NORMAL);
        instruccion.setForeground(Paleta.TEXTO);

        JButton btnNuevoUsuario = new JButton(" Nuevo LOGIN Usuario");
        Paleta.estiloAcento(btnNuevoUsuario);
        btnNuevoUsuario.addActionListener(e -> activarUsuario());

        lblContador.setFont(Paleta.FUENTE_NORMAL);
        lblContador.setForeground(Paleta.TEXTO_SECUNDARIO);

        add(instruccion);
        add(btnNuevoUsuario);
        add(lblContador);

        setSize(420, 140);
        setLocation(40, 40);
    }

    private void activarUsuario() {
        contadorUsuarios++;
        lblContador.setText("Usuarios en línea: " + contadorUsuarios);
        VentanaInicioSesion caja = new VentanaInicioSesion();
        caja.setLocation(120 + contadorUsuarios * 40, 120 + contadorUsuarios * 40);
        caja.setVisible(true);
    }
}

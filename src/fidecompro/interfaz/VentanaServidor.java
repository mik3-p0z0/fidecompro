package fidecompro.interfaz;

import fidecompro.red.Protocolo;
import fidecompro.red.ServidorFidecompro;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/*
 * Consola del servidor Fidecompro multihilos.
 * AUTO-ARRANCA al crearse; los botones permiten detener/reiniciar la
 * escucha durante la demo.
 *
 * EXIT_ON_CLOSE deliberado: cerrar el servidor termina toda la aplicacion,
 * porque sin servidor no hay sistema (las demas ventanas usan DISPOSE).
 *
 * agregarLog() puede invocarse desde CUALQUIER hilo (aceptador, Usuarios):
 * por eso salta al EDT con invokeLater antes de tocar el JTextArea.
 */
public class VentanaServidor extends JFrame {

    private final JTextArea areaLog = new JTextArea();
    private final JButton btnIniciar = new JButton("Iniciar servidor");
    private final JButton btnDetener = new JButton("Detener servidor");
    private final JLabel lblEstado = new JLabel("Estado: detenido");

    private final ServidorFidecompro servidor =
            new ServidorFidecompro(this::agregarLog);

    public VentanaServidor() {
        super("Fidecompro - Servidor (puerto " + Protocolo.PUERTO + ")");
        construirInterfaz();
        iniciarServidor(); // auto-arranque
    }

    private void construirInterfaz() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Paleta.FONDO);

        JPanel barra = Paleta.crearBarraTitulo("Consola del servidor Fidecompro");
        lblEstado.setFont(Paleta.FUENTE_NORMAL);
        lblEstado.setForeground(Paleta.SUPERFICIE);
        barra.add(lblEstado);
        add(barra, BorderLayout.NORTH);

        areaLog.setEditable(false);
        areaLog.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 13));
        areaLog.setBackground(Paleta.SUPERFICIE);
        areaLog.setForeground(Paleta.TEXTO);
        add(new JScrollPane(areaLog), BorderLayout.CENTER);

        btnDetener.setEnabled(false);
        Paleta.estiloPrimario(btnIniciar);
        Paleta.estiloSecundario(btnDetener);
        btnIniciar.addActionListener(e -> iniciarServidor());
        btnDetener.addActionListener(e -> detenerServidor());

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 10));
        botones.setBackground(Paleta.FONDO);
        botones.add(btnIniciar);
        botones.add(btnDetener);
        add(botones, BorderLayout.SOUTH);

        setSize(720, 460);
        setLocationRelativeTo(null);
    }

    private void iniciarServidor() {
        try {
            servidor.iniciar();
            btnIniciar.setEnabled(false);
            btnDetener.setEnabled(true);
            lblEstado.setText("Estado: escuchando en el puerto " + Protocolo.PUERTO);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo iniciar el servidor: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void detenerServidor() {
        servidor.detener();
        btnIniciar.setEnabled(true);
        btnDetener.setEnabled(false);
        lblEstado.setText("Estado: detenido");
    }

    private void agregarLog(String mensaje) {
        String hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        SwingUtilities.invokeLater(() -> {
            areaLog.append("[" + hora + "] " + mensaje + "\n");
            areaLog.setCaretPosition(areaLog.getDocument().getLength());
        });
    }
}

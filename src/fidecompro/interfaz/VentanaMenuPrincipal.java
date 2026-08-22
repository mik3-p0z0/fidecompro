package fidecompro.interfaz;

import fidecompro.logica.Rol;
import fidecompro.red.ClienteFidecompro;
import fidecompro.red.Protocolo;
import fidecompro.red.Sesion;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

/*
 * Menu principal.
 *
 * PRIVILEGIOS POR ROL, version final:
 *   - La GUI muestra u oculta botones segun el rol (usabilidad).
 *   - El SERVIDOR ademas verifica el rol de la sesion en cada comando
 *     (seguridad real). Ocultar el boton es cortesia; rechazar el
 *     comando es proteccion: la GUI se puede esquivar, el servidor no.
 *
 * Facturacion HABILITADA (HU-04): disponible para admin y cajero.
 */
public class VentanaMenuPrincipal extends JFrame {

    private final Sesion sesion;

    public VentanaMenuPrincipal(Sesion sesion) {
        super("Fidecompro - Menú principal");
        this.sesion = sesion;

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Paleta.FONDO);

        // ── Barra superior: titulo + operador y su rol ───────────────────
        JPanel barra = Paleta.crearBarraTitulo("Fidecompro - Menú principal");
        JLabel lblOperador = new JLabel("Operador: " + sesion.getNombreUsuario()
                + " (" + sesion.getRol() + ")");
        lblOperador.setFont(Paleta.FUENTE_NORMAL);
        lblOperador.setForeground(Paleta.SUPERFICIE);
        barra.add(lblOperador);
        add(barra, BorderLayout.NORTH);

        // ── Centro: pregunta + tarjetas de acceso ────────────────────────
        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.setBackground(Paleta.FONDO);
        centro.setBorder(BorderFactory.createEmptyBorder(15, 25, 15, 25));

        JLabel pregunta = new JLabel("¿Qué desea hacer, "
                + sesion.getNombreCompleto() + "?");
        pregunta.setFont(Paleta.FUENTE_NORMAL);
        pregunta.setForeground(Paleta.TEXTO_SECUNDARIO);
        centro.add(pregunta, BorderLayout.NORTH);

        // 4 tarjetas para ADMIN, 3 para CAJERO.
        JPanel tarjetas = new JPanel(new GridLayout(1, 0, 20, 0));
        tarjetas.setBackground(Paleta.FONDO);

        JButton btnClientes = new JButton("Clientes");
        Paleta.estiloPrimario(btnClientes);
        btnClientes.addActionListener(e -> {
            new VentanaClientes(sesion).setVisible(true);
            dispose();
        });

        JButton btnProductos = new JButton("Productos");
        Paleta.estiloPrimario(btnProductos);
        btnProductos.addActionListener(e -> {
            new VentanaProductos(sesion).setVisible(true);
            dispose();
        });

        JButton btnFacturacion = new JButton("Facturación");
        Paleta.estiloAcento(btnFacturacion);
        btnFacturacion.setToolTipText("Emitir una factura (HU-04)");
        btnFacturacion.addActionListener(e -> {
            new VentanaFacturacion(sesion).setVisible(true);
            dispose();
        });

        tarjetas.add(btnClientes);
        tarjetas.add(btnProductos);
        tarjetas.add(btnFacturacion);

        // Gestion de usuarios: SOLO visible para ADMIN (y el servidor
        // rechaza los comandos si alguien lo intenta por fuera).
        if (sesion.getRol() == Rol.ADMIN) {
            JButton btnUsuarios = new JButton("Usuarios");
            Paleta.estiloPrimario(btnUsuarios);
            btnUsuarios.setToolTipText("Gestión de cajeros (solo administrador)");
            btnUsuarios.addActionListener(e -> {
                new VentanaGestionUsuarios(sesion).setVisible(true);
                dispose();
            });
            tarjetas.add(btnUsuarios);
        }

        centro.add(tarjetas, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        // ── Inferior: cerrar sesion ──────────────────────────────────────
        JPanel inferior = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 10));
        inferior.setBackground(Paleta.FONDO);
        JButton btnCerrar = new JButton("Cerrar sesión");
        btnCerrar.setForeground(Paleta.ALERTA);
        btnCerrar.setFont(Paleta.FUENTE_ETIQUETA);
        btnCerrar.setBackground(Paleta.FONDO);
        btnCerrar.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        btnCerrar.setFocusPainted(false);
        btnCerrar.addActionListener(e -> cerrarSesion());
        inferior.add(btnCerrar);
        add(inferior, BorderLayout.SOUTH);

        setSize(sesion.getRol() == Rol.ADMIN ? 780 : 640, 320);
        setLocationRelativeTo(null);
    }

    /*
     * LOGOUT explicito: el servidor invalida el token. Si fallara la
     * conexion, la ventana se cierra igual (la sesion local muere y la
     * del servidor quedara huerfana hasta el reinicio; limitacion
     * aceptada y documentada).
     */
    private void cerrarSesion() {
        try {
            ClienteFidecompro.enviarPeticion(Protocolo.CMD_LOGOUT
                    + Protocolo.SEP_CAMPO + sesion.getToken());
        } catch (java.io.IOException ignorada) {
            // sin conexion: se cierra localmente de todas formas
        }
        new VentanaInicioSesion().setVisible(true);
        dispose();
    }
}

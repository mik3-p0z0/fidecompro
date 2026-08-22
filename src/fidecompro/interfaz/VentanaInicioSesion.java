package fidecompro.interfaz;

import fidecompro.red.ClienteFidecompro;
import fidecompro.red.Protocolo;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/*
 * HU-01: Inicio de sesion.
 *
 * La ventana NO valida credenciales: arma LOGIN|usuario|contrasena, lo
 * envia por socket, y es el SERVIDOR quien verifica hash+salt y estado
 * activo. El cliente solo interpreta OK/DENEGADO/ERROR.
 *
 * DISPOSE_ON_CLOSE: cerrar un login no mata la JVM (el servidor y otros
 * clientes conviven en el mismo proceso durante la demo).
 */
public class VentanaInicioSesion extends JFrame {

    private final JTextField txtUsuario = new JTextField(18);
    private final JPasswordField txtContrasena = new JPasswordField(18);

    public VentanaInicioSesion() {
        super("Fidecompro - Iniciar sesión");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Paleta.FONDO);

        add(Paleta.crearBarraTitulo("Fidecompro - Iniciar sesión"), BorderLayout.NORTH);

        // ── Formulario central
        JPanel centro = new JPanel(new GridBagLayout());
        centro.setBackground(Paleta.FONDO);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 10, 6, 10);
        g.gridx = 0; g.gridwidth = 2;

        JLabel bienvenida = new JLabel("Bienvenido", SwingConstants.CENTER);
        bienvenida.setFont(Paleta.FUENTE_TITULO);
        bienvenida.setForeground(Paleta.TEXTO);
        g.gridy = 0;
        centro.add(bienvenida, g);

        JLabel subtitulo = new JLabel("Acceso restringido, solo personal autorizado");
        subtitulo.setFont(Paleta.FUENTE_NORMAL);
        subtitulo.setForeground(Paleta.TEXTO_SECUNDARIO);
        g.gridy = 1;
        centro.add(subtitulo, g);

        JLabel lblUsuario = new JLabel("Usuario");
        lblUsuario.setFont(Paleta.FUENTE_ETIQUETA);
        g.gridy = 2; g.anchor = GridBagConstraints.WEST;
        centro.add(lblUsuario, g);

        g.gridy = 3;
        centro.add(txtUsuario, g);

        JLabel lblContrasena = new JLabel("Contraseña");
        lblContrasena.setFont(Paleta.FUENTE_ETIQUETA);
        g.gridy = 4;
        centro.add(lblContrasena, g);

        g.gridy = 5;
        centro.add(txtContrasena, g);

        JButton btnIngresar = new JButton("Ingresar");
        Paleta.estiloPrimario(btnIngresar);
        btnIngresar.addActionListener(e -> ingresar());
        // Enter en el campo de contrasena tambien dispara el login.
        txtContrasena.addActionListener(e -> ingresar());
        g.gridy = 6; g.fill = GridBagConstraints.HORIZONTAL;
        centro.add(btnIngresar, g);

        add(centro, BorderLayout.CENTER);
        setSize(420, 380);
        setLocationRelativeTo(null);
    }

    private void ingresar() {
        String usuario = txtUsuario.getText().trim();
        String contrasena = new String(txtContrasena.getPassword());

        if (usuario.isEmpty() || contrasena.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Ingrese usuario y contraseña.",
                    "Datos incompletos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        // '|' y ';' son sintaxis del protocolo: no pueden viajar como dato.
        if (!Protocolo.campoValido(usuario) || !Protocolo.campoValido(contrasena)) {
            JOptionPane.showMessageDialog(this,
                    "Los campos no pueden contener los caracteres '|' ni ';'.",
                    "Caracteres no permitidos", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            String respuesta = ClienteFidecompro.enviarPeticion(
                    Protocolo.CMD_LOGIN + Protocolo.SEP_CAMPO + usuario
                    + Protocolo.SEP_CAMPO + contrasena);
            String[] partes = respuesta.split(Protocolo.SEP_CAMPO_REGEX, -1);

            switch (partes[0]) {
                case Protocolo.RSP_OK -> {
                    // OK|nombreCompleto|ROL|token. El rol decide que muestra
                    // la GUI, pero el que MANDA es el servidor: cada peticion
                    // llevara el token y alla se verifica el privilegio real.
                    if (partes.length != 4) {
                        JOptionPane.showMessageDialog(this,
                                "Respuesta de login inesperada del servidor.",
                                "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    fidecompro.logica.Rol rol;
                    try {
                        rol = fidecompro.logica.Rol.valueOf(partes[2]);
                    } catch (IllegalArgumentException e) {
                        rol = fidecompro.logica.Rol.CAJERO; // ante la duda, el rol MENOS privilegiado
                    }
                    fidecompro.red.Sesion sesion = new fidecompro.red.Sesion(
                            partes[3], usuario, partes[1], rol);
                    new VentanaMenuPrincipal(sesion).setVisible(true);
                    dispose();
                }
                case Protocolo.RSP_DENEGADO ->
                    // Mensaje GENERICO a proposito (criterio HU-01): no se
                    // revela si fallo el usuario o la contrasena.
                    JOptionPane.showMessageDialog(this,
                            "Credenciales inválidas o usuario inactivo.",
                            "Acceso denegado", JOptionPane.ERROR_MESSAGE);
                default ->
                    JOptionPane.showMessageDialog(this,
                            "El servidor reportó un error: " + respuesta,
                            "Error del servidor", JOptionPane.ERROR_MESSAGE);
            }
        } catch (java.io.IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "No se pudo conectar con el servidor.\n"
                    + "Verifique que la aplicación servidor esté iniciada.\n\nDetalle: "
                    + ex.getMessage(),
                    "Sin conexión", JOptionPane.ERROR_MESSAGE);
        }
    }
}

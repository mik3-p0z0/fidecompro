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
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/*
 * GESTION DE USUARIOS (cajas-vendedores) — exclusiva del ADMIN.
 * Solo se llega aqui desde el menu si rol == ADMIN (el boton no existe
 * para el cajero).
 *
 * Resuelve el "huevo y la gallina" de los cajeros: el admin sembrado por
 * el servidor crea a los demas operadores desde esta ventana. Con 4
 * cajeros creados + el admin, la demo de hilos tiene 5 actores reales
 * contra el mismo servidor.
 *
 * Activar/Desactivar en vez de borrar: un usuario que facturo alguna vez
 * no deberia desaparecer del historial (integridad referencial futura);
 * se desactiva y no puede volver a entrar (criterio HU-01: solo activos).
 *
 * La tabla NUNCA muestra hash ni salt: el servidor ni siquiera los envia.
 */
public class VentanaGestionUsuarios extends JFrame {

    /* Sesion del admin: el servidor exige rol ADMIN para estos comandos. */
    private final Sesion sesion;

    private final JTextField txtIdentificacion = new JTextField();
    private final JTextField txtNombreCompleto = new JTextField();
    private final JTextField txtNombreUsuario = new JTextField();
    private final JPasswordField txtContrasena = new JPasswordField();
    private final JComboBox<Rol> comboRol = new JComboBox<>(Rol.values());

    private final JTable tabla;
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Identificación", "Nombre completo", "Usuario", "Rol", "Activo"}, 0) {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    public VentanaGestionUsuarios(Sesion sesion) {
        super("Fidecompro - Gestión de usuarios");
        this.sesion = sesion;

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Paleta.FONDO);

        add(Paleta.crearBarraTitulo("Fidecompro - Gestión de usuarios"),
                BorderLayout.NORTH);

        // ── Formulario de alta ───────────────────────────────────────────
        JPanel form = new JPanel(new GridLayout(0, 2, 12, 8));
        form.setBackground(Paleta.FONDO);
        form.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        form.add(etiqueta("Identificación (cédula)"));
        form.add(etiqueta("Nombre completo"));
        form.add(txtIdentificacion);
        form.add(txtNombreCompleto);
        form.add(etiqueta("Usuario (login)"));
        form.add(etiqueta("Contraseña inicial"));
        form.add(txtNombreUsuario);
        form.add(txtContrasena);
        form.add(etiqueta("Rol"));
        form.add(new JLabel());
        // Por defecto CAJERO: el rol menos privilegiado como opcion inicial
        // (principio de menor privilegio, aplicado hasta en el combo).
        comboRol.setSelectedItem(Rol.CAJERO);
        form.add(comboRol);

        JPanel botonesForm = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        botonesForm.setBackground(Paleta.FONDO);
        JButton btnCrear = new JButton("Crear usuario");
        Paleta.estiloPrimario(btnCrear);
        btnCrear.addActionListener(e -> crearUsuario());
        JButton btnLimpiar = new JButton("Limpiar");
        Paleta.estiloSecundario(btnLimpiar);
        btnLimpiar.addActionListener(e -> limpiarFormulario());
        botonesForm.add(btnCrear);
        botonesForm.add(javax.swing.Box.createHorizontalStrut(12));
        botonesForm.add(btnLimpiar);
        form.add(botonesForm);

        add(form, BorderLayout.CENTER);

        // ── Tabla + acciones sobre el seleccionado ───────────────────────
        JPanel panelTabla = new JPanel(new BorderLayout(8, 8));
        panelTabla.setBackground(Paleta.FONDO);
        panelTabla.setBorder(BorderFactory.createEmptyBorder(4, 20, 12, 20));
        panelTabla.add(etiqueta("Usuarios del sistema"), BorderLayout.NORTH);

        tabla = new JTable(modelo);
        tabla.setFont(Paleta.FUENTE_NORMAL);
        tabla.setRowHeight(24);
        tabla.getTableHeader().setFont(Paleta.FUENTE_ETIQUETA);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setPreferredSize(new java.awt.Dimension(0, 190));
        panelTabla.add(scroll, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        pie.setBackground(Paleta.FONDO);

        JButton btnCambiarEstado = new JButton("Activar / Desactivar seleccionado");
        Paleta.estiloAcento(btnCambiarEstado);
        btnCambiarEstado.addActionListener(e -> cambiarEstadoSeleccionado());
        pie.add(btnCambiarEstado);

        JButton btnVolver = new JButton("Volver al menú");
        Paleta.estiloSecundario(btnVolver);
        btnVolver.addActionListener(e -> {
            new VentanaMenuPrincipal(sesion).setVisible(true);
            dispose();
        });
        pie.add(btnVolver);
        panelTabla.add(pie, BorderLayout.SOUTH);

        add(panelTabla, BorderLayout.SOUTH);

        setSize(800, 580);
        setLocationRelativeTo(null);

        cargarUsuarios();
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(Paleta.FUENTE_ETIQUETA);
        l.setForeground(Paleta.TEXTO);
        return l;
    }

    /* CREAR_USUARIO|ident|nombreCompleto|usuario|contrasena|ROL */
    private void crearUsuario() {
        String ident = txtIdentificacion.getText().trim();
        String nombreCompleto = txtNombreCompleto.getText().trim();
        String nombreUsuario = txtNombreUsuario.getText().trim();
        String contrasena = new String(txtContrasena.getPassword());
        Rol rolNuevo = (Rol) comboRol.getSelectedItem();

        if (ident.isEmpty() || nombreCompleto.isEmpty()
                || nombreUsuario.isEmpty() || contrasena.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Todos los campos son obligatorios.",
                    "Datos incompletos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        for (String campo : new String[]{ident, nombreCompleto, nombreUsuario, contrasena}) {
            if (!Protocolo.campoValido(campo)) {
                JOptionPane.showMessageDialog(this,
                        "Los campos no pueden contener los caracteres '|' ni ';'.",
                        "Caracteres no permitidos", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        try {
            String peticion = String.join(Protocolo.SEP_CAMPO,
                    Protocolo.CMD_CREAR_USUARIO, sesion.getToken(),
                    ident, nombreCompleto,
                    nombreUsuario, contrasena, rolNuevo.name());
            String respuesta = ClienteFidecompro.enviarPeticion(peticion);
            String[] partes = respuesta.split(Protocolo.SEP_CAMPO_REGEX, -1);

            switch (partes[0]) {
                case Protocolo.RSP_OK -> {
                    JOptionPane.showMessageDialog(this,
                            "Usuario creado: " + partes[1],
                            "Éxito", JOptionPane.INFORMATION_MESSAGE);
                    limpiarFormulario();
                    cargarUsuarios();
                }
                case Protocolo.RSP_DUPLICADO ->
                    JOptionPane.showMessageDialog(this,
                            "Ya existe un usuario con ese login o identificación: "
                            + partes[1],
                            "Usuario duplicado", JOptionPane.WARNING_MESSAGE);
                default ->
                    JOptionPane.showMessageDialog(this,
                            "El servidor reportó un error: " + respuesta,
                            "Error del servidor", JOptionPane.ERROR_MESSAGE);
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    /* CAMBIAR_ESTADO_USUARIO|usuario|nuevoEstado (toggle del seleccionado). */
    private void cambiarEstadoSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            JOptionPane.showMessageDialog(this,
                    "Primero seleccione un usuario de la tabla.",
                    "Sin selección", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String nombreUsuario = String.valueOf(modelo.getValueAt(fila, 2));
        boolean activoActual = Boolean.parseBoolean(
                String.valueOf(modelo.getValueAt(fila, 4)));
        boolean nuevoEstado = !activoActual;

        int confirmar = JOptionPane.showConfirmDialog(this,
                (nuevoEstado ? "¿Activar" : "¿Desactivar") + " al usuario '"
                + nombreUsuario + "'?",
                "Confirmar", JOptionPane.YES_NO_OPTION);
        if (confirmar != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            String respuesta = ClienteFidecompro.enviarPeticion(
                    Protocolo.CMD_CAMBIAR_ESTADO_USUARIO + Protocolo.SEP_CAMPO
                    + sesion.getToken() + Protocolo.SEP_CAMPO
                    + nombreUsuario + Protocolo.SEP_CAMPO + nuevoEstado);
            String[] partes = respuesta.split(Protocolo.SEP_CAMPO_REGEX, -1);

            switch (partes[0]) {
                case Protocolo.RSP_OK -> cargarUsuarios();
                case Protocolo.RSP_NO_ENCONTRADO -> {
                    JOptionPane.showMessageDialog(this,
                            "No se encontró el usuario: " + partes[1],
                            "No encontrado", JOptionPane.WARNING_MESSAGE);
                    cargarUsuarios();
                }
                default ->
                    // Incluye la salvaguarda del servidor: "No se puede
                    // desactivar al ultimo administrador activo".
                    JOptionPane.showMessageDialog(this,
                            "El servidor reportó: " + (partes.length > 1 ? partes[1] : respuesta),
                            "Operación rechazada", JOptionPane.WARNING_MESSAGE);
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    /* LISTAR_USUARIOS -> OK;ident|nombre|usuario|ROL|activo;... */
    private void cargarUsuarios() {
        try {
            String respuesta = ClienteFidecompro.enviarPeticion(
                    Protocolo.CMD_LISTAR_USUARIOS + Protocolo.SEP_CAMPO
                    + sesion.getToken());
            if (!respuesta.startsWith(Protocolo.RSP_OK)) {
                JOptionPane.showMessageDialog(this,
                        "El servidor reportó un error: " + respuesta,
                        "Error del servidor", JOptionPane.ERROR_MESSAGE);
                return;
            }
            modelo.setRowCount(0);
            String[] registros = respuesta.split(Protocolo.SEP_REGISTRO, -1);
            for (int i = 1; i < registros.length; i++) {
                String[] u = registros[i].split(Protocolo.SEP_CAMPO_REGEX, -1);
                if (u.length == 5) {
                    String rolLegible;
                    try {
                        rolLegible = Rol.valueOf(u[3]).toString();
                    } catch (IllegalArgumentException e) {
                        rolLegible = u[3];
                    }
                    modelo.addRow(new Object[]{u[0], u[1], u[2], rolLegible, u[4]});
                }
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    private void limpiarFormulario() {
        txtIdentificacion.setText("");
        txtNombreCompleto.setText("");
        txtNombreUsuario.setText("");
        txtContrasena.setText("");
        comboRol.setSelectedItem(Rol.CAJERO);
        txtIdentificacion.requestFocus();
    }

    private void avisarSinConexion(java.io.IOException ex) {
        JOptionPane.showMessageDialog(this,
                "No se pudo conectar con el servidor.\nDetalle: " + ex.getMessage(),
                "Sin conexión", JOptionPane.ERROR_MESSAGE);
    }
}

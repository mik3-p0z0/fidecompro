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
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/*
 * HU-02: Gestion de clientes con opcion de EDICION para admin.
 * el Usuario/cajero solo consulta — los botones de guardar y
 * actualizar no se muestran (rol != ADMIN). La tabla sigue visible.
 */
public class VentanaClientes extends JFrame {

    /* Sesion del operador: aporta el token que viaja en cada peticion
     * (el servidor decide los privilegios reales) y el rol para la GUI. */
    private final Sesion sesion;
    private final Rol rol;

    private final JTextField txtIdentificacion = new JTextField();
    private final JTextField txtNombre = new JTextField();
    private final JTextField txtTelefono = new JTextField();
    private final JTextField txtCorreo = new JTextField();
    private final JTextField txtDireccion = new JTextField();

    private final JTable tabla;
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Identificación", "Nombre", "Teléfono", "Correo", "Dirección"}, 0) {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false; // se edita via formulario + servidor, no en la celda
        }
    };

    public VentanaClientes(Sesion sesion) {
        super("Fidecompro - Clientes");
        this.sesion = sesion;
        this.rol = sesion.getRol();

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Paleta.FONDO);

        add(Paleta.crearBarraTitulo("Fidecompro - Clientes"), BorderLayout.NORTH);

        // Formulario
        JPanel form = new JPanel(new GridLayout(0, 2, 12, 8));
        form.setBackground(Paleta.FONDO);
        form.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        form.add(etiqueta("Identificación"));
        form.add(etiqueta("Nombre / Razón social"));
        form.add(txtIdentificacion);
        form.add(txtNombre);
        form.add(etiqueta("Teléfono"));
        form.add(etiqueta("Correo"));
        form.add(txtTelefono);
        form.add(txtCorreo);
        form.add(etiqueta("Dirección"));
        form.add(new JLabel());
        form.add(txtDireccion);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        botones.setBackground(Paleta.FONDO);

        JButton btnGuardar = new JButton("Guardar cliente");
        Paleta.estiloPrimario(btnGuardar);
        btnGuardar.addActionListener(e -> guardarCliente());

        JButton btnActualizar = new JButton("Actualizar seleccionado");
        Paleta.estiloAcento(btnActualizar);
        btnActualizar.addActionListener(e -> actualizarCliente());

        JButton btnLimpiar = new JButton("Limpiar");
        Paleta.estiloSecundario(btnLimpiar);
        btnLimpiar.addActionListener(e -> limpiarFormulario());

        // Privilegios: el cajero solo consulta.
        if (rol == Rol.ADMIN) {
            botones.add(btnGuardar);
            botones.add(javax.swing.Box.createHorizontalStrut(12));
            botones.add(btnActualizar);
            botones.add(javax.swing.Box.createHorizontalStrut(12));
        }
        botones.add(btnLimpiar);
        form.add(botones);

        add(form, BorderLayout.CENTER);

        //  Tabla
        JPanel panelTabla = new JPanel(new BorderLayout(8, 8));
        panelTabla.setBackground(Paleta.FONDO);
        panelTabla.setBorder(BorderFactory.createEmptyBorder(4, 20, 12, 20));
        panelTabla.add(etiqueta("Clientes registrados"
                + (rol == Rol.ADMIN ? "  (clic en una fila para editar)" : "")),
                BorderLayout.NORTH);

        tabla = new JTable(modelo);
        tabla.setFont(Paleta.FUENTE_NORMAL);
        tabla.setRowHeight(24);
        tabla.getTableHeader().setFont(Paleta.FUENTE_ETIQUETA);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        // Al seleccionar fila, cargar el formulario (solo tiene sentido
        // si se puede editar). getValueIsAdjusting evita el doble disparo
        // del evento durante el arrastre de la seleccion.
        if (rol == Rol.ADMIN) {
            tabla.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting() && tabla.getSelectedRow() >= 0) {
                    cargarFilaEnFormulario(tabla.getSelectedRow());
                }
            });
        }
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setPreferredSize(new java.awt.Dimension(0, 200));
        panelTabla.add(scroll, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pie.setBackground(Paleta.FONDO);
        JButton btnVolver = new JButton("Volver al menú");
        Paleta.estiloSecundario(btnVolver);
        btnVolver.addActionListener(e -> {
            new VentanaMenuPrincipal(sesion).setVisible(true);
            dispose();
        });
        pie.add(btnVolver);
        panelTabla.add(pie, BorderLayout.SOUTH);

        add(panelTabla, BorderLayout.SOUTH);

        // Mismo ajuste que VentanaProductos: tamano holgado y minimo
        // garantizado para que los botones nunca queden fuera de vista.
        setSize(960, 640);
        setMinimumSize(new java.awt.Dimension(880, 600));
        setLocationRelativeTo(null);

        cargarClientes();
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(Paleta.FUENTE_ETIQUETA);
        l.setForeground(Paleta.TEXTO);
        return l;
    }

    /* Copia la fila seleccionada al formulario y bloquea la llave. */
    private void cargarFilaEnFormulario(int fila) {
        txtIdentificacion.setText((String) modelo.getValueAt(fila, 0));
        txtNombre.setText((String) modelo.getValueAt(fila, 1));
        txtTelefono.setText((String) modelo.getValueAt(fila, 2));
        txtCorreo.setText((String) modelo.getValueAt(fila, 3));
        txtDireccion.setText((String) modelo.getValueAt(fila, 4));
        txtIdentificacion.setEditable(false); // la llave no se edita
    }

    private boolean validarCampos(String ident, String nombre, String... resto) {
        if (ident.isEmpty() || nombre.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Identificación y nombre son obligatorios.",
                    "Datos incompletos", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        if (!Protocolo.campoValido(ident) || !Protocolo.campoValido(nombre)) {
            avisarCaracteres();
            return false;
        }
        for (String campo : resto) {
            if (!Protocolo.campoValido(campo)) {
                avisarCaracteres();
                return false;
            }
        }
        return true;
    }

    /* CREAR_CLIENTE: registro nuevo. */
    private void guardarCliente() {
        String ident = txtIdentificacion.getText().trim();
        String nombre = txtNombre.getText().trim();
        String tel = txtTelefono.getText().trim();
        String correo = txtCorreo.getText().trim();
        String dir = txtDireccion.getText().trim();
        if (!validarCampos(ident, nombre, tel, correo, dir)) {
            return;
        }
        enviarYRefrescar(String.join(Protocolo.SEP_CAMPO,
                Protocolo.CMD_CREAR_CLIENTE, sesion.getToken(),
                ident, nombre, tel, correo, dir),
                "Cliente guardado.");
    }

    /* EDITAR_CLIENTE: actualiza el registro cuya llave esta bloqueada. */
    private void actualizarCliente() {
        if (txtIdentificacion.isEditable()) {
            JOptionPane.showMessageDialog(this,
                    "Primero seleccione un cliente de la tabla.",
                    "Sin selección", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String ident = txtIdentificacion.getText().trim();
        String nombre = txtNombre.getText().trim();
        String tel = txtTelefono.getText().trim();
        String correo = txtCorreo.getText().trim();
        String dir = txtDireccion.getText().trim();
        if (!validarCampos(ident, nombre, tel, correo, dir)) {
            return;
        }
        enviarYRefrescar(String.join(Protocolo.SEP_CAMPO,
                Protocolo.CMD_EDITAR_CLIENTE, sesion.getToken(),
                ident, nombre, tel, correo, dir),
                "Cliente actualizado.");
    }

    /* Envio comun de crear/editar + manejo de la respuesta. */
    private void enviarYRefrescar(String peticion, String mensajeExito) {
        try {
            String respuesta = ClienteFidecompro.enviarPeticion(peticion);
            String[] partes = respuesta.split(Protocolo.SEP_CAMPO_REGEX, -1);
            switch (partes[0]) {
                case Protocolo.RSP_OK -> {
                    JOptionPane.showMessageDialog(this, mensajeExito,
                            "Éxito", JOptionPane.INFORMATION_MESSAGE);
                    limpiarFormulario();
                    cargarClientes();
                }
                case Protocolo.RSP_DUPLICADO ->
                    JOptionPane.showMessageDialog(this,
                            "Ya existe un cliente con la identificación: " + partes[1],
                            "Cliente duplicado", JOptionPane.WARNING_MESSAGE);
                case Protocolo.RSP_NO_ENCONTRADO ->
                    JOptionPane.showMessageDialog(this,
                            "No se encontró el cliente: " + partes[1]
                            + "\n(Pudo ser modificado por otra caja; la tabla se refrescará.)",
                            "No encontrado", JOptionPane.WARNING_MESSAGE);
                default ->
                    JOptionPane.showMessageDialog(this,
                            "El servidor reportó un error: " + respuesta,
                            "Error del servidor", JOptionPane.ERROR_MESSAGE);
            }
            if (partes[0].equals(Protocolo.RSP_NO_ENCONTRADO)) {
                cargarClientes();
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    /* LISTAR_CLIENTES -> repuebla la JTable. */
    private void cargarClientes() {
        try {
            String respuesta = ClienteFidecompro.enviarPeticion(
                    Protocolo.CMD_LISTAR_CLIENTES + Protocolo.SEP_CAMPO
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
                String[] c = registros[i].split(Protocolo.SEP_CAMPO_REGEX, -1);
                if (c.length == 5) {
                    modelo.addRow(c);
                }
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    /* Vuelve al modo "crear": llave desbloqueada y seleccion limpia. */
    private void limpiarFormulario() {
        txtIdentificacion.setText("");
        txtNombre.setText("");
        txtTelefono.setText("");
        txtCorreo.setText("");
        txtDireccion.setText("");
        txtIdentificacion.setEditable(true);
        tabla.clearSelection();
        txtIdentificacion.requestFocus();
    }

    private void avisarCaracteres() {
        JOptionPane.showMessageDialog(this,
                "Los campos no pueden contener los caracteres '|' ni ';'.",
                "Caracteres no permitidos", JOptionPane.WARNING_MESSAGE);
    }

    private void avisarSinConexion(java.io.IOException ex) {
        JOptionPane.showMessageDialog(this,
                "No se pudo conectar con el servidor.\nDetalle: " + ex.getMessage(),
                "Sin conexión", JOptionPane.ERROR_MESSAGE);
    }
}

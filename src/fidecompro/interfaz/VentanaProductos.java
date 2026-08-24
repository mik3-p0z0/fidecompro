package fidecompro.interfaz;

import fidecompro.logica.Rol;
import fidecompro.logica.TipoImpuesto;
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
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

/*
 * HU-03: Gestion de productos .
 * Mismo patron maestro-detalle que VentanaClientes: clic en fila carga el
 * formulario, el CODIGO (llave) se bloquea, [Actualizar seleccionado]
 * envia EDITAR_PRODUCTO. El CAJERO solo consulta el inventario.
 */
public class VentanaProductos extends JFrame {

    /* Sesion del operador: token para cada peticion + rol para la GUI. */
    private final Sesion sesion;
    private final Rol rol;

    private final JTextField txtCodigo = new JTextField();
    private final JTextField txtNombre = new JTextField();
    private final JTextField txtPrecio = new JTextField();
    private final JTextField txtStock = new JTextField();
    private final JComboBox<TipoImpuesto> comboImpuesto =
            new JComboBox<>(TipoImpuesto.values());

    private final JTable tabla;
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Código", "Nombre", "Precio", "Stock", "Impuesto"}, 0) {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    public VentanaProductos(Sesion sesion) {
        super("Fidecompro - Productos");
        this.sesion = sesion;
        this.rol = sesion.getRol();

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Paleta.FONDO);

        add(Paleta.crearBarraTitulo("Fidecompro - Productos"), BorderLayout.NORTH);

        // ── Formulario ───────────────────────────────────────────────────
        JPanel form = new JPanel(new GridLayout(0, 2, 12, 8));
        form.setBackground(Paleta.FONDO);
        form.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));

        form.add(etiqueta("Código"));
        form.add(etiqueta("Nombre"));
        form.add(txtCodigo);
        form.add(txtNombre);
        form.add(etiqueta("Precio base"));
        form.add(etiqueta("Stock"));
        form.add(txtPrecio);
        form.add(txtStock);
        form.add(etiqueta("Tipo de impuesto"));
        form.add(new JLabel());
        form.add(comboImpuesto);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        botones.setBackground(Paleta.FONDO);

        JButton btnGuardar = new JButton("Guardar producto");
        Paleta.estiloPrimario(btnGuardar);
        btnGuardar.addActionListener(e -> guardarProducto());

        JButton btnActualizar = new JButton("Actualizar seleccionado");
        Paleta.estiloAcento(btnActualizar);
        btnActualizar.addActionListener(e -> actualizarProducto());

        JButton btnLimpiar = new JButton("Limpiar");
        Paleta.estiloSecundario(btnLimpiar);
        btnLimpiar.addActionListener(e -> limpiarFormulario());

        if (rol == Rol.ADMIN) {
            botones.add(btnGuardar);
            botones.add(javax.swing.Box.createHorizontalStrut(12));
            botones.add(btnActualizar);
            botones.add(javax.swing.Box.createHorizontalStrut(12));
        }
        botones.add(btnLimpiar);
        form.add(botones);

        add(form, BorderLayout.CENTER);

        // ── Tabla de inventario ──────────────────────────────────────────
        JPanel panelTabla = new JPanel(new BorderLayout(8, 8));
        panelTabla.setBackground(Paleta.FONDO);
        panelTabla.setBorder(BorderFactory.createEmptyBorder(4, 20, 12, 20));
        panelTabla.add(etiqueta("Inventario"
                + (rol == Rol.ADMIN ? "  (clic en una fila para editar)" : "")),
                BorderLayout.NORTH);

        tabla = new JTable(modelo);
        tabla.setFont(Paleta.FUENTE_NORMAL);
        tabla.setRowHeight(24);
        tabla.getTableHeader().setFont(Paleta.FUENTE_ETIQUETA);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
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

        // Tamano holgado y minimo garantizado: en pantallas con escala
        // de Windows al 125-150% los botones del formulario quedaban
        // fuera de vista con el tamano anterior.
        setSize(940, 640);
        setMinimumSize(new java.awt.Dimension(860, 600));
        setLocationRelativeTo(null);

        cargarProductos();
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(Paleta.FUENTE_ETIQUETA);
        l.setForeground(Paleta.TEXTO);
        return l;
    }

    /* Fila -> formulario. La columna Impuesto trae la etiqueta legible;
     * se localiza la constante del enum cuyo toString() coincide. */
    private void cargarFilaEnFormulario(int fila) {
        txtCodigo.setText(String.valueOf(modelo.getValueAt(fila, 0)));
        txtNombre.setText(String.valueOf(modelo.getValueAt(fila, 1)));
        txtPrecio.setText(String.valueOf(modelo.getValueAt(fila, 2)));
        txtStock.setText(String.valueOf(modelo.getValueAt(fila, 3)));
        String etiquetaImpuesto = String.valueOf(modelo.getValueAt(fila, 4));
        for (TipoImpuesto t : TipoImpuesto.values()) {
            if (t.toString().equals(etiquetaImpuesto)) {
                comboImpuesto.setSelectedItem(t);
                break;
            }
        }
        txtCodigo.setEditable(false); // la llave no se edita
    }

    /* Validaciones de formato compartidas por crear y actualizar.
     * Devuelve la peticion parcial validada o null si algo fallo. */
    private String validarYArmar(String comando) {
        String codigo = txtCodigo.getText().trim();
        String nombre = txtNombre.getText().trim();
        String precio = txtPrecio.getText().trim();
        String stock = txtStock.getText().trim();
        TipoImpuesto tipo = (TipoImpuesto) comboImpuesto.getSelectedItem();

        if (codigo.isEmpty() || nombre.isEmpty() || precio.isEmpty() || stock.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Todos los campos son obligatorios.",
                    "Datos incompletos", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        for (String campo : new String[]{codigo, nombre, precio, stock}) {
            if (!Protocolo.campoValido(campo)) {
                JOptionPane.showMessageDialog(this,
                        "Los campos no pueden contener los caracteres '|' ni ';'.",
                        "Caracteres no permitidos", JOptionPane.WARNING_MESSAGE);
                return null;
            }
        }
        try {
            Double.parseDouble(precio);
            Integer.parseInt(stock);
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this,
                    "Precio y stock deben ser números (stock entero).",
                    "Formato inválido", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return String.join(Protocolo.SEP_CAMPO,
                comando, sesion.getToken(),
                codigo, nombre, precio, stock, tipo.name());
    }

    private void guardarProducto() {
        String peticion = validarYArmar(Protocolo.CMD_CREAR_PRODUCTO);
        if (peticion != null) {
            enviarYRefrescar(peticion, "Producto guardado.");
        }
    }

    private void actualizarProducto() {
        if (txtCodigo.isEditable()) {
            JOptionPane.showMessageDialog(this,
                    "Primero seleccione un producto de la tabla.",
                    "Sin selección", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String peticion = validarYArmar(Protocolo.CMD_EDITAR_PRODUCTO);
        if (peticion != null) {
            enviarYRefrescar(peticion, "Producto actualizado.");
        }
    }

    private void enviarYRefrescar(String peticion, String mensajeExito) {
        try {
            String respuesta = ClienteFidecompro.enviarPeticion(peticion);
            String[] partes = respuesta.split(Protocolo.SEP_CAMPO_REGEX, -1);
            switch (partes[0]) {
                case Protocolo.RSP_OK -> {
                    JOptionPane.showMessageDialog(this, mensajeExito,
                            "Éxito", JOptionPane.INFORMATION_MESSAGE);
                    limpiarFormulario();
                    cargarProductos();
                }
                case Protocolo.RSP_DUPLICADO ->
                    JOptionPane.showMessageDialog(this,
                            "Ya existe un producto con el código: " + partes[1],
                            "Producto duplicado", JOptionPane.WARNING_MESSAGE);
                case Protocolo.RSP_NO_ENCONTRADO -> {
                    JOptionPane.showMessageDialog(this,
                            "No se encontró el producto: " + partes[1]
                            + "\n(Pudo ser modificado por otra caja; el inventario se refrescará.)",
                            "No encontrado", JOptionPane.WARNING_MESSAGE);
                    cargarProductos();
                }
                default ->
                    JOptionPane.showMessageDialog(this,
                            "El servidor reportó un error: " + respuesta,
                            "Error del servidor", JOptionPane.ERROR_MESSAGE);
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    /* LISTAR_PRODUCTOS -> OK;codigo|nombre|precio|stock|TIPO;... */
    private void cargarProductos() {
        try {
            String respuesta = ClienteFidecompro.enviarPeticion(
                    Protocolo.CMD_LISTAR_PRODUCTOS + Protocolo.SEP_CAMPO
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
                    String impuesto;
                    try {
                        impuesto = TipoImpuesto.valueOf(c[4]).toString();
                    } catch (IllegalArgumentException e) {
                        impuesto = c[4];
                    }
                    modelo.addRow(new Object[]{c[0], c[1], c[2], c[3], impuesto});
                }
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    private void limpiarFormulario() {
        txtCodigo.setText("");
        txtNombre.setText("");
        txtPrecio.setText("");
        txtStock.setText("");
        comboImpuesto.setSelectedIndex(0);
        txtCodigo.setEditable(true);
        tabla.clearSelection();
        txtCodigo.requestFocus();
    }

    private void avisarSinConexion(java.io.IOException ex) {
        JOptionPane.showMessageDialog(this,
                "No se pudo conectar con el servidor.\nDetalle: " + ex.getMessage(),
                "Sin conexión", JOptionPane.ERROR_MESSAGE);
    }
}

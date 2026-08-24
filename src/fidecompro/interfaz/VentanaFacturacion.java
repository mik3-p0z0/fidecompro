package fidecompro.interfaz;

import fidecompro.excepciones.DatosInvalidosException;
import fidecompro.logica.Cliente;
import fidecompro.logica.Factura;
import fidecompro.logica.LineaFactura;
import fidecompro.logica.Producto;
import fidecompro.logica.TipoImpuesto;
import fidecompro.red.ClienteFidecompro;
import fidecompro.red.Protocolo;
import fidecompro.red.Sesion;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;

/*
 * HU-04: Emision de facturas — la pantalla que une todo el proyecto.
 *
 * REUTILIZACION DEL DOMINIO: la ventana arma una Factura REAL (con sus
 * LineaFactura) para la vista previa: los subtotales, impuestos y total
 * que se muestran los calcula el dominio, no la GUI. Pero al confirmar,
 * la GUI NO manda sus calculos: manda solo codigos y cantidades
 * (CREAR_FACTURA) y el SERVIDOR recalcula todo desde la base de datos.
 * La vista previa es cortesia; la verdad la produce el servidor.
 *
 * El descuento de stock ocurre alla, en una transaccion atomica (HU-06):
 * si dos cajas compiten por la ultima unidad, una recibe su factura y la
 * otra un aviso de stock insuficiente, nunca stock negativo.
 */
public class VentanaFacturacion extends JFrame {

    private final Sesion sesion;

    private final JComboBox<Cliente> comboClientes = new JComboBox<>();
    private final JComboBox<Producto> comboProductos = new JComboBox<>();
    private final JSpinner spinnerCantidad =
            new JSpinner(new SpinnerNumberModel(1, 1, 9999, 1));

    /* Lineas agregadas: pares producto+cantidad para armar la peticion. */
    private final ArrayList<Producto> productosLinea = new ArrayList<>();
    private final ArrayList<Integer> cantidadesLinea = new ArrayList<>();

    private final JLabel lblSubtotal = new JLabel("Subtotal:   0.00");
    private final JLabel lblImpuestos = new JLabel("Impuestos:  0.00");
    private final JLabel lblTotal = new JLabel("TOTAL:      0.00");

    private final JTable tabla;
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Producto", "Cant", "P. Unit", "Imp.", "Subtotal"}, 0) {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    public VentanaFacturacion(Sesion sesion) {
        super("Fidecompro - Facturación");
        this.sesion = sesion;

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Paleta.FONDO);

        JPanel barra = Paleta.crearBarraTitulo("Fidecompro - Facturación");
        JLabel lblCajero = new JLabel("Cajero: " + sesion.getNombreUsuario());
        lblCajero.setFont(Paleta.FUENTE_NORMAL);
        lblCajero.setForeground(Paleta.SUPERFICIE);
        barra.add(lblCajero);
        add(barra, BorderLayout.NORTH);

        // ── Seleccion de cliente y de producto+cantidad ──────────────────
        JPanel arriba = new JPanel(new java.awt.GridLayout(0, 1, 8, 8));
        arriba.setBackground(Paleta.FONDO);
        arriba.setBorder(BorderFactory.createEmptyBorder(12, 20, 4, 20));

        JPanel filaCliente = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filaCliente.setBackground(Paleta.FONDO);
        filaCliente.add(etiqueta("Cliente:"));
        comboClientes.setPreferredSize(new java.awt.Dimension(360, 28));
        filaCliente.add(comboClientes);
        arriba.add(filaCliente);

        JPanel filaProducto = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filaProducto.setBackground(Paleta.FONDO);
        filaProducto.add(etiqueta("Producto:"));
        comboProductos.setPreferredSize(new java.awt.Dimension(360, 28));
        filaProducto.add(comboProductos);
        filaProducto.add(etiqueta("Cantidad:"));
        spinnerCantidad.setPreferredSize(new java.awt.Dimension(70, 28));
        filaProducto.add(spinnerCantidad);

        JButton btnAgregar = new JButton("+ Agregar");
        Paleta.estiloAcento(btnAgregar);
        btnAgregar.addActionListener(e -> agregarLinea());
        filaProducto.add(btnAgregar);

        JButton btnQuitar = new JButton("Quitar línea");
        Paleta.estiloSecundario(btnQuitar);
        btnQuitar.addActionListener(e -> quitarLineaSeleccionada());
        filaProducto.add(btnQuitar);
        arriba.add(filaProducto);

        add(arriba, BorderLayout.CENTER);

        // ── Tabla de lineas + totales + acciones ─────────────────────────
        JPanel abajo = new JPanel(new BorderLayout(8, 8));
        abajo.setBackground(Paleta.FONDO);
        abajo.setBorder(BorderFactory.createEmptyBorder(4, 20, 12, 20));

        tabla = new JTable(modelo);
        tabla.setFont(Paleta.FUENTE_NORMAL);
        tabla.setRowHeight(24);
        tabla.getTableHeader().setFont(Paleta.FUENTE_ETIQUETA);
        tabla.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setPreferredSize(new java.awt.Dimension(0, 190));
        abajo.add(scroll, BorderLayout.CENTER);

        JPanel panelTotales = new JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        panelTotales.setBackground(Paleta.SUPERFICIE);
        panelTotales.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Paleta.BORDE, 2),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)));
        for (JLabel l : new JLabel[]{lblSubtotal, lblImpuestos, lblTotal}) {
            l.setFont(new java.awt.Font("Monospaced", java.awt.Font.BOLD, 14));
            l.setForeground(Paleta.TEXTO);
            panelTotales.add(l);
        }

        JButton btnGenerar = new JButton("Generar factura");
        Paleta.estiloAcento(btnGenerar);
        btnGenerar.addActionListener(e -> generarFactura());
        panelTotales.add(btnGenerar);

        JPanel este = new JPanel(new BorderLayout());
        este.setBackground(Paleta.FONDO);
        este.add(panelTotales, BorderLayout.NORTH);
        abajo.add(este, BorderLayout.EAST);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pie.setBackground(Paleta.FONDO);
        JButton btnVolver = new JButton("Volver al menú");
        Paleta.estiloSecundario(btnVolver);
        btnVolver.addActionListener(e -> {
            new VentanaMenuPrincipal(sesion).setVisible(true);
            dispose();
        });
        pie.add(btnVolver);
        abajo.add(pie, BorderLayout.SOUTH);

        add(abajo, BorderLayout.SOUTH);

        setSize(920, 660);
        setMinimumSize(new java.awt.Dimension(860, 620));
        setLocationRelativeTo(null);

        cargarClientes();
        cargarProductos();
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(Paleta.FUENTE_ETIQUETA);
        l.setForeground(Paleta.TEXTO);
        return l;
    }

    // ─── Carga de combos desde el servidor ──────────────────────────────
    /* LISTAR_CLIENTES -> combo. Cada item ES un objeto Cliente del
     * dominio; el combo muestra su toString(). */
    private void cargarClientes() {
        try {
            String respuesta = ClienteFidecompro.enviarPeticion(
                    Protocolo.CMD_LISTAR_CLIENTES + Protocolo.SEP_CAMPO
                    + sesion.getToken());
            if (!respuesta.startsWith(Protocolo.RSP_OK)) {
                avisarErrorServidor(respuesta);
                return;
            }
            comboClientes.removeAllItems();
            String[] registros = respuesta.split(Protocolo.SEP_REGISTRO, -1);
            for (int i = 1; i < registros.length; i++) {
                String[] c = registros[i].split(Protocolo.SEP_CAMPO_REGEX, -1);
                if (c.length == 5) {
                    comboClientes.addItem(new Cliente(c[0], c[1], c[2], c[3], c[4]));
                }
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    /* LISTAR_PRODUCTOS -> combo, solo los que tienen stock > 0. */
    private void cargarProductos() {
        try {
            String respuesta = ClienteFidecompro.enviarPeticion(
                    Protocolo.CMD_LISTAR_PRODUCTOS + Protocolo.SEP_CAMPO
                    + sesion.getToken());
            if (!respuesta.startsWith(Protocolo.RSP_OK)) {
                avisarErrorServidor(respuesta);
                return;
            }
            comboProductos.removeAllItems();
            String[] registros = respuesta.split(Protocolo.SEP_REGISTRO, -1);
            for (int i = 1; i < registros.length; i++) {
                String[] c = registros[i].split(Protocolo.SEP_CAMPO_REGEX, -1);
                if (c.length == 5) {
                    try {
                        Producto p = new Producto(c[0], c[1],
                                Double.parseDouble(c[2]), Integer.parseInt(c[3]),
                                TipoImpuesto.valueOf(c[4]));
                        if (p.getStock() > 0) {
                            comboProductos.addItem(p);
                        }
                    } catch (DatosInvalidosException | IllegalArgumentException e) {
                        // registro malformado: se omite del combo
                    }
                }
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    // ─── Lineas de la vista previa ──────────────────────────────────────
    /*
     * Valida contra el stock LEIDO (cortesia inmediata para la caja) y
     * agrega la linea. La validacion definitiva y atomica es del servidor.
     */
    private void agregarLinea() {
        Producto producto = (Producto) comboProductos.getSelectedItem();
        if (producto == null) {
            JOptionPane.showMessageDialog(this,
                    "No hay productos con stock disponibles.",
                    "Sin productos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int cantidad = (Integer) spinnerCantidad.getValue();

        // Suma lo ya agregado del mismo producto para no prometer de mas.
        int yaAgregado = 0;
        for (int i = 0; i < productosLinea.size(); i++) {
            if (productosLinea.get(i).equals(producto)) {
                yaAgregado += cantidadesLinea.get(i);
            }
        }
        if (!producto.hayStock(yaAgregado + cantidad)) {
            JOptionPane.showMessageDialog(this,
                    "Stock insuficiente de '" + producto.getNombre()
                    + "': hay " + producto.getStock() + " y la factura ya lleva "
                    + yaAgregado + ".",
                    "Stock insuficiente", JOptionPane.WARNING_MESSAGE);
            return;
        }

        productosLinea.add(producto);
        cantidadesLinea.add(cantidad);

        LineaFactura linea = new LineaFactura(producto, cantidad);
        modelo.addRow(new Object[]{
                producto.getNombre(), cantidad,
                String.format("%.2f", linea.getPrecioUnitario()),
                Math.round(linea.getTarifaImpuesto() * 100) + "%",
                String.format("%.2f", linea.getSubtotalLinea())});
        actualizarTotales();
    }

    private void quitarLineaSeleccionada() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            JOptionPane.showMessageDialog(this,
                    "Seleccione una línea de la tabla.",
                    "Sin selección", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        productosLinea.remove(fila);
        cantidadesLinea.remove(fila);
        modelo.removeRow(fila);
        actualizarTotales();
    }

    /* Los totales de la vista previa los calcula el DOMINIO (Factura). */
    private void actualizarTotales() {
        Factura previa = construirFacturaPrevia();
        lblSubtotal.setText(String.format("Subtotal:  %10.2f", previa.getSubtotal()));
        lblImpuestos.setText(String.format("Impuestos: %10.2f", previa.getTotalImpuestos()));
        lblTotal.setText(String.format("TOTAL:     %10.2f", previa.getTotal()));
    }

    private Factura construirFacturaPrevia() {
        Cliente cliente = (Cliente) comboClientes.getSelectedItem();
        Factura previa = new Factura("(vista previa)",
                cliente != null ? cliente
                        : new Cliente("", "Sin cliente", "", "", ""),
                sesion.getNombreUsuario());
        try {
            for (int i = 0; i < productosLinea.size(); i++) {
                previa.agregarLinea(productosLinea.get(i), cantidadesLinea.get(i));
            }
        } catch (DatosInvalidosException e) {
            // no ocurre: agregarLinea() ya valido al armar la lista
        }
        return previa;
    }

    // ─── Confirmacion: CREAR_FACTURA ────────────────────────────────────
    private void generarFactura() {
        Cliente cliente = (Cliente) comboClientes.getSelectedItem();
        if (cliente == null) {
            JOptionPane.showMessageDialog(this,
                    "Registre al menos un cliente antes de facturar.",
                    "Sin cliente", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (productosLinea.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "Agregue al menos un producto a la factura.",
                    "Factura vacía", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // CREAR_FACTURA|token|identCliente|n|cod1|cant1|...|codN|cantN
        StringBuilder peticion = new StringBuilder(Protocolo.CMD_CREAR_FACTURA)
                .append(Protocolo.SEP_CAMPO).append(sesion.getToken())
                .append(Protocolo.SEP_CAMPO).append(cliente.getIdentificacion())
                .append(Protocolo.SEP_CAMPO).append(productosLinea.size());
        for (int i = 0; i < productosLinea.size(); i++) {
            peticion.append(Protocolo.SEP_CAMPO)
                    .append(productosLinea.get(i).getCodigo())
                    .append(Protocolo.SEP_CAMPO)
                    .append(cantidadesLinea.get(i));
        }

        try {
            String respuesta = ClienteFidecompro.enviarPeticion(peticion.toString());
            String[] partes = respuesta.split(Protocolo.SEP_CAMPO_REGEX, -1);

            if (partes[0].equals(Protocolo.RSP_OK) && partes.length == 5) {
                // OK|numero|subtotal|impuestos|total (cifras del SERVIDOR)
                JOptionPane.showMessageDialog(this,
                        "Factura " + partes[1] + " generada.\n\n"
                        + "Subtotal:  " + partes[2] + "\n"
                        + "Impuestos: " + partes[3] + "\n"
                        + "TOTAL:     " + partes[4] + "\n\n"
                        + "Comprobante exportado: " + partes[1] + ".txt",
                        "Factura emitida", JOptionPane.INFORMATION_MESSAGE);
                limpiarFactura();
                cargarProductos(); // stock fresco para la siguiente venta
            } else if (partes[0].equals(Protocolo.RSP_ERROR) && partes.length > 1) {
                // Ej.: stock insuficiente porque OTRA caja gano la carrera.
                JOptionPane.showMessageDialog(this,
                        partes[1] + "\nEl inventario se refrescará.",
                        "No se pudo facturar", JOptionPane.WARNING_MESSAGE);
                cargarProductos();
            } else {
                avisarErrorServidor(respuesta);
            }
        } catch (java.io.IOException ex) {
            avisarSinConexion(ex);
        }
    }

    private void limpiarFactura() {
        productosLinea.clear();
        cantidadesLinea.clear();
        modelo.setRowCount(0);
        actualizarTotales();
    }

    private void avisarErrorServidor(String respuesta) {
        JOptionPane.showMessageDialog(this,
                "El servidor reportó un error: " + respuesta,
                "Error del servidor", JOptionPane.ERROR_MESSAGE);
    }

    private void avisarSinConexion(java.io.IOException ex) {
        JOptionPane.showMessageDialog(this,
                "No se pudo conectar con el servidor.\nDetalle: " + ex.getMessage(),
                "Sin conexión", JOptionPane.ERROR_MESSAGE);
    }
}

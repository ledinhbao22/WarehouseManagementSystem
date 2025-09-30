package InvidualProject.WarehouseManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.*;
import java.text.NumberFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Food Warehouse Manager – Java Swing (single-file) Requirements implemented
 * per user spec: - Add item: id, category, entry date, expiry date, base price.
 * - Display all, warn if expiry < 30 days. - Pricing (estimate): * Normal: base
 * price. * Expiring (<30 days left): 20% off per-item.
 *      * Extra 10% off if ORDER subtotal > 500,000 VND. - Update item by ID. -
 * Delete item by ID. - Find item by ID (print/show or warn if not found). -
 * Export to CSV. - Buttons-based UI. - Code attributes/fields in ENGLISH.
 */
public class WarehouseManagerSwing extends JFrame {

    // ===== Model =====================================================================
    static class FoodItem {

        String id;
        String category;          // e.g., Meat, Veggie, Dairy, Frozen, Snack, Other
        LocalDate entryDate;      // date added to warehouse
        LocalDate expiryDate;     // expiry date
        double basePrice;         // base price per unit (VND)

        FoodItem(String id, String category, LocalDate entryDate, LocalDate expiryDate, double basePrice) {
            this.id = id;
            this.category = category;
            this.entryDate = entryDate;
            this.expiryDate = expiryDate;
            this.basePrice = basePrice;
        }
    }

    static class InventoryService {

        private final java.util.List<FoodItem> items = new ArrayList<>();

        public java.util.List<FoodItem> getItems() {
            return items;
        }

        public boolean add(FoodItem item) {
            if (findById(item.id) != null) {
                return false; // prevent duplicate IDs
            }
            items.add(item);
            return true;
        }

        public FoodItem findById(String id) {
            for (FoodItem it : items) {
                if (it.id.equalsIgnoreCase(id)) {
                    return it;
                }
            }
            return null;
        }

        public boolean deleteById(String id) {
            FoodItem it = findById(id);
            return it != null && items.remove(it);
        }

        public boolean updateById(String id, FoodItem replacement) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).id.equalsIgnoreCase(id)) {
                    items.set(i, replacement);
                    return true;
                }
            }
            return false;
        }

        public String statusOf(FoodItem it, LocalDate today) {
            if (today.isAfter(it.expiryDate)) {
                return "Expired";
            }
            long days = Duration.between(today.atStartOfDay(), it.expiryDate.atStartOfDay()).toDays();
            if (days <= 30) {
                return "Expiring (<30d)";
            }
            return "OK";
        }

        public long daysToExpiry(FoodItem it, LocalDate today) {
            return Duration.between(today.atStartOfDay(), it.expiryDate.atStartOfDay()).toDays();
        }

        // Pricing rules (per-item then order-level)
        public double priceForItem(FoodItem it, LocalDate today) {
            boolean expiring = !today.isAfter(it.expiryDate) && daysToExpiry(it, today) <= 30;
            double price = it.basePrice;
            if (expiring) {
                price *= 0.8; // 20% off
            }
            return price;
        }

        public double applyOrderLevelDiscount(double subtotal) {
            return subtotal > 500_000 ? subtotal * 0.9 : subtotal; // additional 10% off
        }
    }

    static class InventoryTableModel extends AbstractTableModel {

        private final String[] cols = {"ID", "Category", "Entry Date", "Expiry Date", "Base Price (VND)", "Status", "Days to Expiry"};
        private final DateTimeFormatter df = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        private final InventoryService service;
        private LocalDate today = LocalDate.now();

        InventoryTableModel(InventoryService service) {
            this.service = service;
        }

        public void refreshToday() {
            today = LocalDate.now();
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return service.getItems().size();
        }

        @Override
        public int getColumnCount() {
            return cols.length;
        }

        @Override
        public String getColumnName(int c) {
            return cols[c];
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return switch (c) {
                case 4 ->
                    Double.class;
                case 6 ->
                    Long.class;
                default ->
                    String.class;
            };
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }

        @Override
        public Object getValueAt(int r, int c) {
            FoodItem it = service.getItems().get(r);
            return switch (c) {
                case 0 ->
                    it.id;
                case 1 ->
                    it.category;
                case 2 ->
                    it.entryDate.format(df);
                case 3 ->
                    it.expiryDate.format(df);
                case 4 ->
                    it.basePrice;
                case 5 ->
                    service.statusOf(it, today);
                case 6 ->
                    service.daysToExpiry(it, today);
                default ->
                    "";
            };
        }

        public FoodItem getItemAt(int r) {
            return service.getItems().get(r);
        }
    }

    // ===== UI =======================================================================
    private final InventoryService service = new InventoryService();
    private final InventoryTableModel model = new InventoryTableModel(service);
    private final JTable table = new JTable(model);
    private final TableRowSorter<InventoryTableModel> sorter = new TableRowSorter<>(model);

    private final JTextField tfSearch = new JTextField(); // general filter (optional)

    private final DateTimeFormatter df = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final NumberFormat vnd = NumberFormat.getInstance(new Locale("vi", "VN"));

    public WarehouseManagerSwing() {
        super("Food Warehouse Manager");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 680);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(12, 12));

        // Toolbar
        JPanel top = new JPanel(new BorderLayout(10, 10));
        top.setBorder(new EmptyBorder(10, 10, 0, 10));

        JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton btnAdd = new JButton("Add Item");
        JButton btnUpdate = new JButton("Update by ID");
        JButton btnDelete = new JButton("Delete by ID");
        JButton btnFind = new JButton("Find by ID");
        JButton btnPricing = new JButton("Pricing (Checkout)");
        JButton btnExport = new JButton("Export CSV");
        JButton btnRefresh = new JButton("Refresh Today");
        leftBtns.add(btnAdd);
        leftBtns.add(btnUpdate);
        leftBtns.add(btnDelete);
        leftBtns.add(btnFind);
        leftBtns.add(btnPricing);
        leftBtns.add(btnExport);
        leftBtns.add(btnRefresh);

        JPanel rightSearch = new JPanel(new BorderLayout(6, 0));
        rightSearch.add(new JLabel("Filter:"), BorderLayout.WEST);
        rightSearch.add(tfSearch, BorderLayout.CENTER);

        top.add(leftBtns, BorderLayout.WEST);
        top.add(rightSearch, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        // Table
        table.setRowSorter(sorter);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setRowHeight(26);
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Filtering (general)
        tfSearch.getDocument().addDocumentListener(new DocumentListener() {
            void update() {
                String text = tfSearch.getText().trim();
                if (text.isEmpty()) {
                    sorter.setRowFilter(null);
                } else {
                    sorter.setRowFilter(RowFilter.regexFilter("(?i)" + PatternUtil.escapeRegex(text)));
                }
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                update();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                update();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                update();
            }
        });

        // Button actions
        btnAdd.addActionListener(this::onAdd);
        btnUpdate.addActionListener(e -> onUpdateById());
        btnDelete.addActionListener(e -> onDeleteById());
        btnFind.addActionListener(e -> onFindById());
        btnPricing.addActionListener(e -> onCheckout());
        btnExport.addActionListener(e -> onExportCsv());
        btnRefresh.addActionListener(e -> model.refreshToday());

        seed();
    }

    private void seed() {
        service.add(new FoodItem("P001", "Meat", LocalDate.now().minusDays(5), LocalDate.now().plusDays(20), 300_000));
        service.add(new FoodItem("V101", "Veggie", LocalDate.now().minusDays(2), LocalDate.now().plusDays(2), 45_000));
        service.add(new FoodItem("D055", "Dairy", LocalDate.now().minusDays(8), LocalDate.now().plusDays(40), 110_000));
        model.fireTableDataChanged();
    }

    // ===== Actions ==================================================================
    private void onAdd(ActionEvent e) {
        ItemDialog dlg = new ItemDialog(this, null);
        dlg.setVisible(true);
        if (dlg.result != null) {
            if (!service.add(dlg.result)) {
                JOptionPane.showMessageDialog(this, "ID already exists!", "Error", JOptionPane.ERROR_MESSAGE);
            }
            model.fireTableDataChanged();
        }
    }

    private void onUpdateById() {
        String id = JOptionPane.showInputDialog(this, "Enter ID to update:");
        if (id == null || id.isBlank()) {
            return;
        }
        FoodItem it = service.findById(id.trim());
        if (it == null) {
            JOptionPane.showMessageDialog(this, "ID not found.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        ItemDialog dlg = new ItemDialog(this, it);
        dlg.setVisible(true);
        if (dlg.result != null) {
            service.updateById(it.id, dlg.result);
            model.fireTableDataChanged();
        }
    }

    private void onDeleteById() {
        String id = JOptionPane.showInputDialog(this, "Enter ID to delete:");
        if (id == null || id.isBlank()) {
            return;
        }
        boolean ok = service.deleteById(id.trim());
        JOptionPane.showMessageDialog(this, ok ? "Deleted." : "ID not found.", ok ? "Success" : "Info", ok ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        model.fireTableDataChanged();
    }

    private void onFindById() {
        String id = JOptionPane.showInputDialog(this, "Enter ID to find:");
        if (id == null || id.isBlank()) {
            return;
        }
        FoodItem it = service.findById(id.trim());
        if (it == null) {
            JOptionPane.showMessageDialog(this, "ID not found.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String msg = "ID: " + it.id + "\n"
        + "Category: " + it.category + "\n"
        + "Entry: " + it.entryDate.format(df) + "\n"
        + "Expiry: " + it.expiryDate.format(df) + "\n"
        + "Base Price: " + vnd.format(it.basePrice) + " VND\n"
        + "Status: " + service.statusOf(it, LocalDate.now());

JOptionPane.showMessageDialog(this, msg, "Item Details", JOptionPane.INFORMATION_MESSAGE);

    }

    private void onCheckout() {
        int[] sel = table.getSelectedRows();
        if (sel.length == 0) {
            JOptionPane.showMessageDialog(this, "Select one or more rows to checkout.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        java.util.List<FoodItem> selected = new ArrayList<>();
        for (int viewRow : sel) {
            selected.add(model.getItemAt(table.convertRowIndexToModel(viewRow)));
        }
        CheckoutDialog dlg = new CheckoutDialog(this, selected, service);
        dlg.setVisible(true);
    }

    private void onExportCsv() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Export CSV");
        fc.setSelectedFile(new File("food_warehouse.csv"));
        int res = fc.showSaveDialog(this);
        if (res == JFileChooser.APPROVE_OPTION) {
            File file = fc.getSelectedFile();
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(file))) {
                // header
                for (int c = 0; c < model.getColumnCount(); c++) {
                    bw.write(model.getColumnName(c));
                    if (c < model.getColumnCount() - 1) {
                        bw.write(",");
                    }
                }
                bw.newLine();
                // rows (respect filters)
                for (int r = 0; r < table.getRowCount(); r++) {
                    int mr = table.convertRowIndexToModel(r);
                    StringBuilder sb = new StringBuilder();
                    for (int c = 0; c < model.getColumnCount(); c++) {
                        Object val = model.getValueAt(mr, c);
                        String s = String.valueOf(val).replace("\"", "\"\"");
                        if (s.contains(",") || s.contains("\"")) {
                            s = "\"" + s + "\"";
                        }
                        sb.append(s);
                        if (c < model.getColumnCount() - 1) {
                            sb.append(",");
                        }
                    }
                    bw.write(sb.toString());
                    bw.newLine();
                }
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "File write error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            JOptionPane.showMessageDialog(this, "Exported: " + file.getAbsolutePath(), "Export", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    // ===== Dialogs ==================================================================
    class ItemDialog extends JDialog {

        private final JTextField tfId = new JTextField();
        private final JComboBox<String> cbCategory = new JComboBox<>(new String[]{"Meat", "Veggie", "Dairy", "Frozen", "Snack", "Other"});
        private final JTextField tfEntry = new JTextField();
        private final JTextField tfExpiry = new JTextField();
        private final JSpinner spBase = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 1_000_000_000.0, 1_000.0));

        FoodItem result = null;

        ItemDialog(Frame owner, FoodItem existing) {
            super(owner, existing == null ? "Add Item" : "Update Item", true);
            setSize(460, 310);
            setLocationRelativeTo(owner);
            setLayout(new BorderLayout(10, 10));

            JPanel form = new JPanel(new GridBagLayout());
            form.setBorder(new EmptyBorder(10, 10, 10, 10));
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;
            int r = 0;
            addRow(form, gc, r++, "ID", tfId);
            addRow(form, gc, r++, "Category", cbCategory);
            tfEntry.setToolTipText("dd/MM/yyyy");
            tfExpiry.setToolTipText("dd/MM/yyyy");
            addRow(form, gc, r++, "Entry Date (dd/MM/yyyy)", tfEntry);
            addRow(form, gc, r++, "Expiry Date (dd/MM/yyyy)", tfExpiry);
            addRow(form, gc, r++, "Base Price (VND)", spBase);

            if (existing != null) {
                tfId.setText(existing.id);
                tfId.setEditable(false);
                cbCategory.setSelectedItem(existing.category);
                tfEntry.setText(existing.entryDate.format(df));
                tfExpiry.setText(existing.expiryDate.format(df));
                spBase.setValue(existing.basePrice);
            }

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            JButton btnOk = new JButton(existing == null ? "Add" : "Save");
            JButton btnCancel = new JButton("Cancel");
            buttons.add(btnOk);
            buttons.add(btnCancel);

            btnOk.addActionListener(e -> {
                try {
                    String id = tfId.getText().trim();
                    if (id.isEmpty()) {
                        throw new IllegalArgumentException("ID is required");
                    }
                    String cat = Objects.toString(cbCategory.getSelectedItem(), "Other");
                    LocalDate entry = parseDate(tfEntry.getText());
                    LocalDate expiry = parseDate(tfExpiry.getText());
                    if (expiry.isBefore(entry)) {
                        throw new IllegalArgumentException("Expiry must be after entry date");
                    }
                    double base = ((Number) spBase.getValue()).doubleValue();
                    result = new FoodItem(id, cat, entry, expiry, base);
                    dispose();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(this, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
                }
            });
            btnCancel.addActionListener(e -> dispose());

            add(form, BorderLayout.CENTER);
            add(buttons, BorderLayout.SOUTH);
        }

        private void addRow(JPanel p, GridBagConstraints gc, int row, String label, JComponent comp) {
            gc.gridx = 0;
            gc.gridy = row;
            gc.weightx = 0;
            p.add(new JLabel(label), gc);
            gc.gridx = 1;
            gc.gridy = row;
            gc.weightx = 1;
            p.add(comp, gc);
        }

        private LocalDate parseDate(String s) {
            try {
                return LocalDate.parse(s.trim(), df);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid date, format dd/MM/yyyy");
            }
        }
    }

    static class QtyRow {

        FoodItem item;
        JSpinner qty;

        QtyRow(FoodItem item) {
            this.item = item;
            this.qty = new JSpinner(new SpinnerNumberModel(1, 1, 1_000_000, 1));
        }
    }

    class CheckoutDialog extends JDialog {

        CheckoutDialog(Frame owner, java.util.List<FoodItem> items, InventoryService svc) {
            super(owner, "Pricing (Checkout)", true);
            setSize(520, 440);
            setLocationRelativeTo(owner);
            setLayout(new BorderLayout(10, 10));

            JPanel listPanel = new JPanel(new GridBagLayout());
            listPanel.setBorder(new EmptyBorder(10, 10, 0, 10));
            GridBagConstraints gc = new GridBagConstraints();
            gc.insets = new Insets(6, 6, 6, 6);
            gc.fill = GridBagConstraints.HORIZONTAL;
            gc.weightx = 1;

            java.util.List<QtyRow> rows = new ArrayList<>();
            int r = 0;
            for (FoodItem it : items) {
                QtyRow qr = new QtyRow(it);
                rows.add(qr);
                String status = svc.statusOf(it, LocalDate.now());
                String label = it.id + " | " + it.category + " | Base: " + vnd.format(it.basePrice)
                        + " VND | Status: " + status + ("Expiring (<30d)".equals(status) ? " (20% off)" : "");
                gc.gridx = 0;
                gc.gridy = r;
                listPanel.add(new JLabel(label), gc);
                gc.gridx = 1;
                gc.gridy = r;
                gc.weightx = 0;
                listPanel.add(qr.qty, gc);
                r++;
            }

            JTextArea ta = new JTextArea(6, 40);
            ta.setEditable(false);
            JScrollPane sp = new JScrollPane(ta);
            sp.setBorder(new EmptyBorder(0, 10, 0, 10));

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
            JButton btnRecalc = new JButton("Recalculate");
            JButton btnClose = new JButton("Close");
            buttons.add(btnRecalc);
            buttons.add(btnClose);

            Runnable recalc = () -> {
                LocalDate today = LocalDate.now();
                double subtotal = 0;
                StringBuilder sb = new StringBuilder();
                sb.append("Item Details (per rules)");
                for (QtyRow qr : rows) {
                    double unit = svc.priceForItem(qr.item, today);
                    int q = (Integer) qr.qty.getValue();
                    double line = unit * q;
                    subtotal += line;
                    sb.append(String.format(Locale.US, "- %s x %d: unit %s VND → line %s VND",
                            qr.item.id, q, vnd.format(unit), vnd.format(line)));
                }
                sb.append("-----------------------------");
                sb.append("Subtotal: ").append(vnd.format(subtotal)).append(" VND");
                if (subtotal > 500_000) {
                    sb.append("Order discount (10%): -").append(vnd.format(subtotal * 0.1)).append(" VND");
                }
                double total = svc.applyOrderLevelDiscount(subtotal);
                sb.append("TOTAL: ").append(vnd.format(total)).append(" VND");
                ta.setText(sb.toString());
            };

            btnRecalc.addActionListener(e -> recalc.run());
            btnClose.addActionListener(e -> dispose());

            add(listPanel, BorderLayout.NORTH);
            add(sp, BorderLayout.CENTER);
            add(buttons, BorderLayout.SOUTH);

            recalc.run();
        }
    }

    // ===== Utils ====================================================================
static class PatternUtil {
    public static String escapeRegex(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if ("\\. ^$|?*+()[]{}".indexOf(c) >= 0) {
                sb.append('\\'); // thêm dấu backslash
            }
            sb.append(c);
        }
        return sb.toString();
    }
}


    // ===== Main =====================================================================
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            new WarehouseManagerSwing().setVisible(true);
        });
    }
}

package mlearning.desktop;

import mlearning.adapter.LearningController;
import mlearning.adapter.LearningViewModel;
import mlearning.usecase.prepare.PrepareDataset;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/** Dataset view: collects selections and renders source/sample output, never reads a file or API. */
final class DatasetPanel extends JPanel {
    private static final List<String> SOURCE_KEYS = List.of("bundled", "openml");
    private final LearningViewModel model;
    private final LearningController controller;
    private final SwingTaskRunner tasks;
    private final JComboBox<String> source = new JComboBox<>(new String[]{"Bundled Iris (offline)", "OpenML Iris (live API)"});
    private final List<JCheckBox> features = new ArrayList<>();
    private final JButton prepare = new JButton("Prepare dataset");
    private final JTextArea description = new JTextArea(5, 18);
    private final JTable sample = new JTable();
    private PrepareDataset.Output rendered;
    private boolean restoringSource;

    DatasetPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(8, 12));
        this.model = model; this.controller = controller; this.tasks = tasks;
        setBorder(BorderFactory.createTitledBorder("01 / Dataset"));
        JPanel inputs = new JPanel(); inputs.setLayout(new BoxLayout(inputs, BoxLayout.Y_AXIS));
        JLabel label = new JLabel("Dataset source"); label.setLabelFor(source);
        source.setName("dataset-source"); source.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        inputs.add(label); inputs.add(source); inputs.add(Box.createVerticalStrut(15));
        inputs.add(new JLabel("Input measurements (cm)"));
        for (String feature : List.of("Sepal length", "Sepal width", "Petal length", "Petal width")) {
            JCheckBox checkBox = new JCheckBox(feature, true);
            checkBox.setName("feature-" + features.size());
            features.add(checkBox); inputs.add(checkBox);
            checkBox.addActionListener(event -> model.datasetSelectionChanged());
        }
        inputs.add(Box.createVerticalStrut(12));
        inputs.add(new JLabel("Target: flower species (fixed)"));
        inputs.add(Box.createVerticalStrut(15));
        prepare.setName("prepare-dataset"); prepare.setMnemonic(KeyEvent.VK_D);
        prepare.addActionListener(event -> prepare()); inputs.add(prepare);
        source.addActionListener(event -> { if (!restoringSource) model.datasetSelectionChanged(); });
        for (Component child : inputs.getComponents()) if (child instanceof JComponent component) component.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(inputs, BorderLayout.NORTH);
        description.setEditable(false); description.setLineWrap(true); description.setWrapStyleWord(true);
        description.setOpaque(false); description.setName("dataset-description");
        description.getAccessibleContext().setAccessibleName("Dataset description and source");
        description.setText("150 flowers, four measurements, three species.\n\nSelect features, then prepare the dataset. Bundled data needs no internet connection.");
        JPanel details = new JPanel(new BorderLayout(0, 10));
        details.add(description, BorderLayout.NORTH);
        sample.setName("dataset-sample"); sample.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        sample.getAccessibleContext().setAccessibleName("Example measurements and species");
        JScrollPane scroll = new JScrollPane(sample); scroll.setPreferredSize(new Dimension(230, 150));
        details.add(scroll, BorderLayout.CENTER); add(details, BorderLayout.CENTER);
        model.addListener(event -> refresh());
        refresh();
    }

    void prepare() {
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < features.size(); i++) if (features.get(i).isSelected()) selected.add(i);
        String selectedSource = SOURCE_KEYS.get(source.getSelectedIndex());
        tasks.run("Preparing the dataset...", () -> controller.prepare(selectedSource, selected));
    }

    private void refresh() {
        source.setEnabled(!model.busy()); prepare.setEnabled(!model.busy());
        features.forEach(checkBox -> checkBox.setEnabled(!model.busy()));
        PrepareDataset.Output data = model.dataset();
        if (data == null || data == rendered) return;
        rendered = data;
        if (model.reopened() != null) restoreSelection(model.reopened().selection());
        description.setText(data.count() + " examples / " + data.classes().size() + " species\nSource: " + data.source()
                + "\n\nSelect measurements on the left; the input block matches the selected features.");
        List<String> headers = new ArrayList<>(data.features()); headers.add("Species");
        Object[][] rows = new Object[data.sample().size()][];
        for (int i = 0; i < rows.length; i++) {
            PrepareDataset.Row row = data.sample().get(i);
            List<Object> values = new ArrayList<>(row.values()); values.add(row.label()); rows[i] = values.toArray();
        }
        sample.setModel(new DefaultTableModel(rows, headers.toArray()) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        });
        for (int i = 0; i < sample.getColumnCount(); i++) sample.getColumnModel().getColumn(i).setPreferredWidth(120);
    }

    private void restoreSelection(PrepareDataset.Input selection) {
        restoringSource = true;
        try { source.setSelectedIndex(SOURCE_KEYS.indexOf(selection.source())); }
        finally { restoringSource = false; }
        for (int i = 0; i < features.size(); i++) features.get(i).setSelected(selection.features().contains(i));
    }
}

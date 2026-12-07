package mlearning.views;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;

import mlearning.interface_adapter.LearningController;
import mlearning.interface_adapter.LearningViewModel;
import mlearning.use_case.prepare.PrepareDataset;

/**
 * Dataset view: collects selections and renders source/sample output, never reads a file or API.
 */
final class DatasetPanel extends JPanel {
    private static final List<String> SOURCE_KEYS = List.of("bundled", "openml");
    private static final List<String> FEATURE_NAMES =
            List.of("Sepal length", "Sepal width", "Petal length", "Petal width");
    private static final int PANEL_HORIZONTAL_GAP = 8;
    private static final int PANEL_VERTICAL_GAP = 12;
    private static final int SOURCE_HEIGHT = 32;
    private static final int SECTION_GAP = 15;
    private static final int TARGET_GAP = 12;
    private static final Dimension SAMPLE_SIZE = new Dimension(230, 150);
    private static final int SAMPLE_COLUMN_WIDTH = 120;

    private final LearningViewModel model;
    private final LearningController controller;
    private final SwingTaskRunner tasks;
    private final JComboBox<String> source =
            new JComboBox<>(new String[] {"Bundled Iris (offline)", "OpenML Iris (live API)"});
    private final List<JCheckBox> features = new ArrayList<>();
    private final JButton prepare = new JButton("Prepare dataset");
    private final JTextArea description = new JTextArea(5, 18);
    private final JTable sample = new JTable();
    private PrepareDataset.Output rendered;
    private boolean restoringSource;

    DatasetPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(PANEL_HORIZONTAL_GAP, PANEL_VERTICAL_GAP));
        this.model = model;
        this.controller = controller;
        this.tasks = tasks;
        setBorder(BorderFactory.createTitledBorder("01 / Dataset"));
        add(createInputs(), BorderLayout.NORTH);
        add(createDetails(), BorderLayout.CENTER);
        model.addListener(event -> refresh());
        refresh();
    }

    private JPanel createInputs() {
        final JPanel inputs = new JPanel();
        inputs.setLayout(new BoxLayout(inputs, BoxLayout.Y_AXIS));
        final JLabel label = new JLabel("Dataset source");
        label.setLabelFor(source);
        source.setName("dataset-source");
        source.setMaximumSize(new Dimension(Integer.MAX_VALUE, SOURCE_HEIGHT));
        inputs.add(label);
        inputs.add(source);
        inputs.add(Box.createVerticalStrut(SECTION_GAP));
        inputs.add(new JLabel("Input measurements (cm)"));
        addFeatureOptions(inputs);
        inputs.add(Box.createVerticalStrut(TARGET_GAP));
        inputs.add(new JLabel("Target: flower species (fixed)"));
        inputs.add(Box.createVerticalStrut(SECTION_GAP));
        prepare.setName("prepare-dataset");
        prepare.setMnemonic(KeyEvent.VK_D);
        prepare.addActionListener(event -> prepare());
        inputs.add(prepare);
        source.addActionListener(
                event -> {
                    if (!restoringSource) {
                        model.datasetSelectionChanged();
                    }
                });
        for (Component child : inputs.getComponents()) {
            if (child instanceof JComponent component) {
                component.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }
        return inputs;
    }

    private void addFeatureOptions(JPanel inputs) {
        for (String feature : FEATURE_NAMES) {
            final JCheckBox checkBox = new JCheckBox(feature, true);
            checkBox.setName("feature-" + features.size());
            features.add(checkBox);
            inputs.add(checkBox);
            checkBox.addActionListener(event -> model.datasetSelectionChanged());
        }
    }

    private JPanel createDetails() {
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setOpaque(false);
        description.setName("dataset-description");
        description.getAccessibleContext().setAccessibleName("Dataset description and source");
        description.setText(
                "150 flowers, four measurements, three species.\n\n"
                    + "Select features, then prepare the dataset. Bundled data needs no internet"
                    + " connection.");
        final JPanel details = new JPanel(new BorderLayout(0, 10));
        details.add(description, BorderLayout.NORTH);
        sample.setName("dataset-sample");
        sample.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        sample.getAccessibleContext().setAccessibleName("Example measurements and species");
        final JScrollPane scroll = new JScrollPane(sample);
        scroll.setPreferredSize(SAMPLE_SIZE);
        details.add(scroll, BorderLayout.CENTER);
        return details;
    }

    void prepare() {
        final List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < features.size(); i++) {
            if (features.get(i).isSelected()) {
                selected.add(i);
            }
        }
        final String selectedSource = SOURCE_KEYS.get(source.getSelectedIndex());
        tasks.run("Preparing the dataset...", () -> controller.prepare(selectedSource, selected));
    }

    private void refresh() {
        source.setEnabled(!model.busy());
        prepare.setEnabled(!model.busy());
        features.forEach(checkBox -> checkBox.setEnabled(!model.busy()));
        final PrepareDataset.Output data = model.dataset();
        if (data != null && data != rendered) {
            renderDataset(data);
        }
    }

    private void renderDataset(PrepareDataset.Output data) {
        rendered = data;
        if (model.reopened() != null) {
            restoreSelection(model.reopened().selection());
        }
        description.setText(
                data.count()
                        + " examples / "
                        + data.classes().size()
                        + " species\nSource: "
                        + data.source()
                        + "\n\n"
                        + "Select measurements on the left; the input block matches the selected"
                        + " features.");
        final List<String> headers = new ArrayList<>(data.features());
        headers.add("Species");
        final Object[][] rows = new Object[data.sample().size()][];
        for (int i = 0; i < rows.length; i++) {
            final PrepareDataset.Row row = data.sample().get(i);
            final List<Object> values = new ArrayList<>(row.values());
            values.add(row.label());
            rows[i] = values.toArray();
        }
        sample.setModel(
                new DefaultTableModel(rows, headers.toArray()) {
                    @Override
                    public boolean isCellEditable(int row, int column) {
                        return false;
                    }
                });
        for (int i = 0; i < sample.getColumnCount(); i++) {
            sample.getColumnModel().getColumn(i).setPreferredWidth(SAMPLE_COLUMN_WIDTH);
        }
    }

    private void restoreSelection(PrepareDataset.Input selection) {
        restoringSource = true;
        try {
            source.setSelectedIndex(SOURCE_KEYS.indexOf(selection.source()));
        }
        finally {
            restoringSource = false;
        }
        for (int i = 0; i < features.size(); i++) {
            features.get(i).setSelected(selection.features().contains(i));
        }
    }
}

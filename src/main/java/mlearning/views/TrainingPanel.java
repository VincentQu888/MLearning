package mlearning.views;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.text.ParseException;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableModel;

import mlearning.interface_adapter.LearningController;
import mlearning.interface_adapter.LearningViewModel;
import mlearning.use_case.experiment.ExperimentFiles;
import mlearning.use_case.train.TrainNetwork;

/** Training controls and results. Numerical learning is delegated through the controller. */
final class TrainingPanel extends JPanel {
    private static final int HORIZONTAL_GAP = 8;
    private static final int PANEL_PADDING = 12;
    private static final int SECTION_GAP = 10;
    private static final int RESULT_GAP = 18;
    private static final float RESULT_FONT_SIZE = 18f;
    private static final int PERCENT_SCALE = 100;

    private final LearningViewModel model;
    private final JSpinner epochs = new JSpinner(new SpinnerNumberModel(250, 1, 1000, 1));
    private final JSpinner rate = new JSpinner(new SpinnerNumberModel(0.03, 0.001, 0.1, 0.001));
    private final JButton train = new JButton("Train model");
    private final JLabel accuracy = new JLabel("-- held-out accuracy");
    private final JLabel loss = new JLabel("Final training loss: --");
    private final JTextArea details = new JTextArea(4, 25);
    private final TrainingHistory history = new TrainingHistory();
    private TrainNetwork.Output rendered;
    private ExperimentFiles.Reopened renderedExperiment;

    TrainingPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(HORIZONTAL_GAP, PANEL_PADDING));
        this.model = model;
        setBorder(BorderFactory.createEmptyBorder(PANEL_PADDING, PANEL_PADDING, PANEL_PADDING, PANEL_PADDING));
        train.setName("train-model");
        train.setMnemonic(KeyEvent.VK_T);
        train.addActionListener(event -> startTraining(controller, tasks));
        add(createControls(), BorderLayout.NORTH);
        add(history, BorderLayout.CENTER);
        model.addListener(event -> refresh());
        refresh();
    }

    private JPanel createControls() {
        final JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(createSettingsFields());
        top.add(Box.createVerticalStrut(SECTION_GAP));
        top.add(train);
        top.add(Box.createVerticalStrut(RESULT_GAP));
        accuracy.setName("held-out-accuracy");
        accuracy.setFont(accuracy.getFont().deriveFont(Font.BOLD, RESULT_FONT_SIZE));
        loss.setName("training-loss");
        top.add(accuracy);
        top.add(loss);
        top.add(Box.createVerticalStrut(SECTION_GAP));
        details.setEditable(false);
        details.setOpaque(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.getAccessibleContext().setAccessibleName("Training split and result details");
        top.add(details);
        for (Component child : top.getComponents()) {
            if (child instanceof JComponent component) {
                component.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }
        return top;
    }

    private JPanel createSettingsFields() {
        final JPanel fields = new JPanel(new GridLayout(2, 2, 10, 6));
        final JLabel epochLabel = new JLabel("Epochs (1-1000)");
        epochLabel.setLabelFor(epochs);
        final JLabel rateLabel = new JLabel("Learning rate");
        rateLabel.setLabelFor(rate);
        epochs.setName("training-epochs");
        rate.setName("training-rate");
        rate.setEditor(new JSpinner.NumberEditor(rate, "0.0##################"));
        fields.add(epochLabel);
        fields.add(rateLabel);
        fields.add(epochs);
        fields.add(rate);
        return fields;
    }

    private void startTraining(LearningController controller, SwingTaskRunner tasks) {
        final TrainNetwork.Input settings = readSettings();
        if (settings != null) {
            tasks.run("Training in Java... Results appear when the run completes.",
                    () -> controller.train(settings.epochs(), settings.learningRate()));
        }
    }

    TrainNetwork.Input readSettings() {
        TrainNetwork.Input settings = null;
        try {
            epochs.commitEdit();
            rate.commitEdit();
            settings = new TrainNetwork.Input(((Number) epochs.getValue()).intValue(),
                    ((Number) rate.getValue()).doubleValue());
        }
        catch (ParseException exception) {
            model.fail("Enter valid epochs (1-1000) and a learning rate (0.001-0.1).");
        }
        return settings;
    }

    private void refresh() {
        if (model.reopened() != renderedExperiment) {
            renderedExperiment = model.reopened();
            if (renderedExperiment != null) {
                setSpinnerValue(epochs, renderedExperiment.settings().epochs());
                setSpinnerValue(rate, renderedExperiment.settings().learningRate());
            }
        }
        final boolean enabled = model.canTrain();
        train.setEnabled(enabled);
        for (JSpinner spinner : List.of(epochs, rate)) {
            spinner.setEnabled(enabled);
            ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setEnabled(enabled);
        }
        final TrainNetwork.Output result = model.training();
        if (result != rendered || result == null) {
            rendered = result;
            showResult(result);
        }
    }

    private void showResult(TrainNetwork.Output result) {
        if (result == null) {
            accuracy.setText("-- held-out accuracy");
            loss.setText("Final training loss: --");
            details.setText("80% training / 20% held out. Split seed: 207.\n"
                    + "An epoch is one pass through the training data.\n"
                    + "Apply a network, then train to see results.");
            history.showLosses(List.of());
        }
        else {
            accuracy.setText(String.format(Locale.ROOT, "%.1f%% held-out accuracy", result.accuracy() * PERCENT_SCALE));
            loss.setText(String.format(Locale.ROOT, "Final training loss: %.4f",
                    result.losses().get(result.losses().size() - 1)));
            details.setText(result.trainingCount() + " training / " + result.testCount() + " held-out examples.\n"
                    + result.losses().size() + " epochs / split seed " + result.splitSeed()
                    + ".\nSmall-sample accuracy is not a guarantee.");
            history.showLosses(result.losses());
        }
    }

    private static void setSpinnerValue(JSpinner spinner, Number value) {
        spinner.setValue(value);
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setValue(value);
    }

    private static final class TrainingHistory extends JTabbedPane {
        private final LossChart chart = new LossChart();
        private final JTable table = new JTable();

        TrainingHistory() {
            chart.setName("loss-chart");
            addTab("Learning curve", chart);
            table.setName("epoch-losses");
            table.getAccessibleContext().setAccessibleName("Epoch-by-epoch training cross-entropy");
            addTab("Epoch losses", new JScrollPane(table));
        }

        void showLosses(List<Double> losses) {
            chart.setLosses(losses);
            if (losses.isEmpty()) {
                table.setModel(new DefaultTableModel());
            }
            else {
                table.setModel(new AbstractTableModel() {
                    @Override
                    public int getRowCount() {
                        return losses.size();
                    }

                    @Override
                    public int getColumnCount() {
                        return 2;
                    }

                    @Override
                    public String getColumnName(int column) {
                        return switch (column) {
                            case 0 -> "Epoch";
                            default -> "Training cross-entropy";
                        };
                    }

                    @Override
                    public Object getValueAt(int row, int column) {
                        return switch (column) {
                            case 0 -> row + 1;
                            default -> String.format(Locale.ROOT, "%.6f", losses.get(row));
                        };
                    }
                });
            }
        }
    }
}

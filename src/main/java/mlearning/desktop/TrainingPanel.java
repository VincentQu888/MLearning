package mlearning.desktop;

import mlearning.adapter.LearningController;
import mlearning.adapter.LearningViewModel;
import mlearning.usecase.experiment.ExperimentFiles;
import mlearning.usecase.train.TrainNetwork;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.Locale;

/** Training controls and results. Numerical learning is delegated through the controller. */
final class TrainingPanel extends JPanel {
    private final LearningViewModel model;
    private final JSpinner epochs = new JSpinner(new SpinnerNumberModel(250, 1, 1000, 1));
    private final JSpinner rate = new JSpinner(new SpinnerNumberModel(0.03, 0.001, 0.1, 0.001));
    private final JButton train = new JButton("Train model");
    private final JLabel accuracy = new JLabel("-- held-out accuracy");
    private final JLabel loss = new JLabel("Final training loss: --");
    private final JTextArea details = new JTextArea(4, 25);
    private final LossChart chart = new LossChart();
    private final JTable table = new JTable();
    private TrainNetwork.Output rendered;
    private ExperimentFiles.Reopened renderedExperiment;

    TrainingPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(8, 12)); this.model = model;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel top = new JPanel(); top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JPanel fields = new JPanel(new GridLayout(2, 2, 10, 6));
        JLabel epochLabel = new JLabel("Epochs (1-1000)"); epochLabel.setLabelFor(epochs);
        JLabel rateLabel = new JLabel("Learning rate"); rateLabel.setLabelFor(rate);
        epochs.setName("training-epochs"); rate.setName("training-rate");
        rate.setEditor(new JSpinner.NumberEditor(rate, "0.0##################"));
        fields.add(epochLabel); fields.add(rateLabel); fields.add(epochs); fields.add(rate); top.add(fields);
        train.setName("train-model"); train.setMnemonic(KeyEvent.VK_T);
        train.addActionListener(event -> {
            TrainNetwork.Input settings = readSettings();
            if (settings == null) return;
            tasks.run("Training in Java... Results appear when the run completes.",
                    () -> controller.train(settings.epochs(), settings.learningRate()));
        });
        top.add(Box.createVerticalStrut(10)); top.add(train); top.add(Box.createVerticalStrut(18));
        accuracy.setName("held-out-accuracy"); accuracy.setFont(accuracy.getFont().deriveFont(Font.BOLD, 18f));
        loss.setName("training-loss"); top.add(accuracy); top.add(loss); top.add(Box.createVerticalStrut(10));
        details.setEditable(false); details.setOpaque(false); details.setLineWrap(true); details.setWrapStyleWord(true);
        details.getAccessibleContext().setAccessibleName("Training split and result details"); top.add(details);
        for (Component child : top.getComponents()) if (child instanceof JComponent component) component.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(top, BorderLayout.NORTH);
        JTabbedPane results = new JTabbedPane();
        chart.setName("loss-chart"); results.addTab("Learning curve", chart);
        table.setName("epoch-losses"); table.getAccessibleContext().setAccessibleName("Epoch-by-epoch training cross-entropy");
        results.addTab("Epoch losses", new JScrollPane(table)); add(results, BorderLayout.CENTER);
        model.addListener(event -> refresh()); refresh();
    }

    TrainNetwork.Input readSettings() {
        try { epochs.commitEdit(); rate.commitEdit(); }
        catch (java.text.ParseException exception) {
            model.fail("Enter valid epochs (1-1000) and a learning rate (0.001-0.1).");
            return null;
        }
        return new TrainNetwork.Input(((Number) epochs.getValue()).intValue(), ((Number) rate.getValue()).doubleValue());
    }

    private void refresh() {
        if (model.reopened() != renderedExperiment) {
            renderedExperiment = model.reopened();
            if (renderedExperiment != null) {
                setSpinnerValue(epochs, renderedExperiment.settings().epochs());
                setSpinnerValue(rate, renderedExperiment.settings().learningRate());
            }
        }
        train.setEnabled(model.canTrain());
        for (JSpinner spinner : new JSpinner[]{epochs, rate}) {
            spinner.setEnabled(model.canTrain()); ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setEnabled(model.canTrain());
        }
        TrainNetwork.Output result = model.training();
        if (result == rendered && result != null) return;
        rendered = result;
        if (result == null) {
            accuracy.setText("-- held-out accuracy"); loss.setText("Final training loss: --");
            details.setText("80% training / 20% held out. Split seed: 207.\nAn epoch is one pass through the training data.\nApply a network, then train to see results.");
            chart.setLosses(java.util.List.of()); table.setModel(new javax.swing.table.DefaultTableModel());
        } else {
            accuracy.setText(String.format(Locale.ROOT, "%.1f%% held-out accuracy", result.accuracy() * 100));
            loss.setText(String.format(Locale.ROOT, "Final training loss: %.4f", result.losses().get(result.losses().size() - 1)));
            details.setText(result.trainingCount() + " training / " + result.testCount() + " held-out examples.\n" + result.losses().size()
                    + " epochs / split seed " + result.splitSeed() + ".\nSmall-sample accuracy is not a guarantee.");
            chart.setLosses(result.losses());
            table.setModel(new AbstractTableModel() {
                @Override public int getRowCount() { return result.losses().size(); }
                @Override public int getColumnCount() { return 2; }
                @Override public String getColumnName(int column) { return column == 0 ? "Epoch" : "Training cross-entropy"; }
                @Override public Object getValueAt(int row, int column) { return column == 0 ? row + 1 : String.format(Locale.ROOT, "%.6f", result.losses().get(row)); }
            });
        }
    }

    private static void setSpinnerValue(JSpinner spinner, Number value) {
        spinner.setValue(value);
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setValue(value);
    }
}

package mlearning.desktop;

import mlearning.adapter.LearningController;
import mlearning.adapter.LearningViewModel;
import mlearning.usecase.prepare.PrepareDataset;
import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Prediction form with labelled numeric inputs and textual probabilities. */
final class PredictionPanel extends JPanel {
    private final LearningViewModel model;
    private final JPanel fields = new JPanel(new GridLayout(0, 2, 8, 10));
    private final List<JSpinner> inputs = new ArrayList<>();
    private final JButton predict = new JButton("Predict species");
    private final JTextArea result = new JTextArea(9, 25);
    private PrepareDataset.Output rendered;

    PredictionPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(8, 15)); this.model = model;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel top = new JPanel(); top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(new JLabel("Enter measurements in centimetres.")); top.add(Box.createVerticalStrut(15));
        top.add(fields); top.add(Box.createVerticalStrut(15));
        predict.setName("predict-species"); predict.setMnemonic(KeyEvent.VK_P);
        predict.addActionListener(event -> {
            List<Double> values = new ArrayList<>();
            for (JSpinner input : inputs) {
                try { input.commitEdit(); }
                catch (java.text.ParseException exception) { model.fail("Enter a number between -10000 and 10000 for every measurement."); input.requestFocusInWindow(); return; }
                values.add(((Number) input.getValue()).doubleValue());
            }
            tasks.run("Predicting the flower species...", () -> controller.predict(values));
        });
        top.add(predict);
        for (Component child : top.getComponents()) if (child instanceof JComponent component) component.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(top, BorderLayout.NORTH);
        result.setName("prediction-result"); result.setEditable(false); result.setLineWrap(true); result.setWrapStyleWord(true);
        result.getAccessibleContext().setAccessibleName("Predicted species and class probabilities");
        add(new JScrollPane(result), BorderLayout.CENTER);
        model.addListener(event -> refresh()); refresh();
    }

    private void refresh() {
        PrepareDataset.Output data = model.dataset();
        if (data != null && data != rendered) {
            rendered = data; inputs.clear(); fields.removeAll();
            for (int i = 0; i < data.features().size(); i++) {
                JSpinner input = new JSpinner(new SpinnerNumberModel(data.sample().get(0).values().get(i).doubleValue(), -10000.0, 10000.0, 0.1));
                input.setName("prediction-input-" + i);
                JLabel label = new JLabel(data.features().get(i)); label.setLabelFor(input);
                fields.add(label); fields.add(input); inputs.add(input);
            }
            fields.revalidate(); fields.repaint();
        }
        predict.setEnabled(model.canPredict());
        for (JSpinner input : inputs) {
            input.setEnabled(model.canPredict()); ((JSpinner.DefaultEditor) input.getEditor()).getTextField().setEnabled(model.canPredict());
        }
        if (model.prediction() == null) { result.setText("Train the current network to unlock predictions."); }
        else {
            var prediction = model.prediction();
            StringBuilder text = new StringBuilder("Predicted species: " + prediction.label() + "\n\n");
            for (int i = 0; i < prediction.classes().size(); i++) {
                text.append(String.format(Locale.ROOT, "%s: %.1f%%\n", prediction.classes().get(i), prediction.probabilities().get(i) * 100));
            }
            text.append("\nModel probabilities are not calibrated certainty. Unfamiliar examples may be unreliable.");
            result.setText(text.toString());
        }
    }
}

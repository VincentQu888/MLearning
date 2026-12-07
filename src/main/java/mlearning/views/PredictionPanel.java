package mlearning.views;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.text.ParseException;
import java.util.ArrayList;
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
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;

import mlearning.interface_adapter.LearningController;
import mlearning.interface_adapter.LearningViewModel;
import mlearning.use_case.prepare.PrepareDataset;

/** Prediction form with labelled numeric inputs and textual probabilities. */
final class PredictionPanel extends JPanel {
    private static final int HORIZONTAL_GAP = 8;
    private static final int SECTION_GAP = 15;
    private static final int PADDING = 12;
    private static final int PERCENT_SCALE = 100;

    private final LearningViewModel model;
    private final JPanel fields = new JPanel(new GridLayout(0, 2, 8, 10));
    private final List<JSpinner> inputs = new ArrayList<>();
    private final JButton predict = new JButton("Predict species");
    private final JTextArea result = new JTextArea(9, 25);
    private PrepareDataset.Output rendered;

    PredictionPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(HORIZONTAL_GAP, SECTION_GAP));
        this.model = model;
        setBorder(BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING));
        final JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(new JLabel("Enter measurements in centimetres."));
        top.add(Box.createVerticalStrut(SECTION_GAP));
        top.add(fields);
        top.add(Box.createVerticalStrut(SECTION_GAP));
        predict.setName("predict-species");
        predict.setMnemonic(KeyEvent.VK_P);
        predict.addActionListener(event -> predict(controller, tasks));
        top.add(predict);
        for (Component child : top.getComponents()) {
            if (child instanceof JComponent component) {
                component.setAlignmentX(Component.LEFT_ALIGNMENT);
            }
        }
        add(top, BorderLayout.NORTH);
        result.setName("prediction-result");
        result.setEditable(false);
        result.setLineWrap(true);
        result.setWrapStyleWord(true);
        result.getAccessibleContext()
                .setAccessibleName("Predicted species and class probabilities");
        add(new JScrollPane(result), BorderLayout.CENTER);
        model.addListener(event -> refresh());
        refresh();
    }

    private void predict(LearningController controller, SwingTaskRunner tasks) {
        final List<Double> values = new ArrayList<>();
        boolean valid = true;
        for (JSpinner input : inputs) {
            try {
                input.commitEdit();
                values.add(((Number) input.getValue()).doubleValue());
            }
            catch (ParseException exception) {
                model.fail("Enter a number between -10000 and 10000 for every measurement.");
                input.requestFocusInWindow();
                valid = false;
                break;
            }
        }
        if (valid) {
            tasks.run("Predicting the flower species...", () -> controller.predict(values));
        }
    }

    private void refresh() {
        final PrepareDataset.Output data = model.dataset();
        if (data != null && data != rendered) {
            rendered = data;
            inputs.clear();
            fields.removeAll();
            for (int i = 0; i < data.features().size(); i++) {
                final JSpinner input =
                        new JSpinner(
                                new SpinnerNumberModel(
                                        data.sample().get(0).values().get(i).doubleValue(),
                                        -10000.0,
                                        10000.0,
                                        0.1));
                input.setName("prediction-input-" + i);
                final JLabel label = new JLabel(data.features().get(i));
                label.setLabelFor(input);
                fields.add(label);
                fields.add(input);
                inputs.add(input);
            }
            fields.revalidate();
            fields.repaint();
        }
        predict.setEnabled(model.canPredict());
        for (JSpinner input : inputs) {
            input.setEnabled(model.canPredict());
            ((JSpinner.DefaultEditor) input.getEditor())
                    .getTextField()
                    .setEnabled(model.canPredict());
        }
        if (model.prediction() == null) {
            result.setText("Train the current network to unlock predictions.");
        }
        else {
            final var prediction = model.prediction();
            final StringBuilder text =
                    new StringBuilder("Predicted species: " + prediction.label() + "\n\n");
            for (int i = 0; i < prediction.classes().size(); i++) {
                text.append(
                        String.format(
                                Locale.ROOT,
                                "%s: %.1f%%\n",
                                prediction.classes().get(i),
                                prediction.probabilities().get(i) * PERCENT_SCALE));
            }
            text.append(
                    "\n"
                        + "Model probabilities are not calibrated certainty. Unfamiliar examples"
                        + " may be unreliable.");
            result.setText(text.toString());
        }
    }
}

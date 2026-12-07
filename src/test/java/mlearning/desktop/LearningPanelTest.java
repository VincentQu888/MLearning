package mlearning.desktop;

import mlearning.adapter.*;
import mlearning.entity.LearningProject;
import mlearning.infrastructure.*;
import mlearning.usecase.prepare.PrepareDatasetInteractor;
import mlearning.usecase.build.BuildNetworkInteractor;
import mlearning.usecase.train.TrainNetworkInteractor;
import mlearning.usecase.predict.PredictClassInteractor;
import mlearning.usecase.experiment.ExperimentInteractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormatSymbols;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises native Swing components and the real Java application without needing a display. */
class LearningPanelTest {
    @TempDir Path directory;
    private LearningViewModel model;
    private LearningPanel view;
    private String experimentFile;

    @BeforeEach void create() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            model = new LearningViewModel(); LearningProject project = new LearningProject();
            IrisDatasetGateway datasets = new IrisDatasetGateway();
            LearningController controller = new LearningController(new PrepareDatasetInteractor(project, datasets),
                    new BuildNetworkInteractor(project), new TrainNetworkInteractor(project, new NeuralNetworkTrainer()),
                    new PredictClassInteractor(project), new ExperimentInteractor(project, datasets, new JsonExperimentStore()),
                    model, SwingUtilities::invokeLater);
            view = new LearningPanel(model, controller, new SwingTaskRunner(model), (parent, saving) -> experimentFile);
        });
    }

    private <T extends Component> T named(String name, Class<T> type) { return type.cast(find(view, name)); }
    static Component find(Component component, String name) {
        if (name.equals(component.getName())) return component;
        if (component instanceof Container container) for (Component child : container.getComponents()) {
            Component found = find(child, name); if (found != null) return found;
        }
        return null;
    }

    private void task(String button) throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            model.addListener(event -> { if (!model.busy()) finished.countDown(); });
            JButton action = named(button, JButton.class); assertTrue(action.isEnabled(), button); action.doClick();
        });
        assertTrue(finished.await(8, TimeUnit.SECONDS), "Timed out: " + button);
        SwingUtilities.invokeAndWait(() -> {});
    }

    @Test void completeSwingWorkflowUsesRealTrainingAndInvalidatesStaleResults() throws Exception {
        task("prepare-dataset"); task("apply-network"); task("train-model");
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(model.training().accuracy() >= 0.85);
            assertEquals(250, named("epoch-losses", JTable.class).getRowCount());
            JTabbedPane tabs = named("workflow-tabs", JTabbedPane.class); tabs.setSelectedIndex(1);
            assertTrue(named("predict-species", JButton.class).isEnabled());
        });
        task("predict-species");
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("setosa", model.prediction().label());
            assertTrue(named("prediction-result", JTextArea.class).getText().contains("setosa"));
            named("workflow-tabs", JTabbedPane.class).setSelectedIndex(0);
            paint(view); // Also paints the real loss chart and block renderer in headless mode.
            named("network-layers", JList.class).setSelectedIndex(1);
            named("hidden-neurons", JSpinner.class).setValue(12);
            assertFalse(named("predict-species", JButton.class).isEnabled());
            assertFalse(named("train-model", JButton.class).isEnabled());
            assertNull(model.training());
        });
    }

    @Test void editsReordersValidatesAndPreparesDifferentFeatures() throws Exception {
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            named("add-dense", JButton.class).doClick(); assertEquals(4, model.layers().size());
            named("hidden-activation", JComboBox.class).setSelectedItem("RELU");
            assertEquals("RELU", model.layers().get(2).activation());
            named("move-layer-up", JButton.class).doClick();
            assertEquals("RELU", model.layers().get(1).activation());
            named("remove-layer", JButton.class).doClick(); assertEquals(3, model.layers().size());
            named("network-layers", JList.class).setSelectedIndex(2);
            named("move-layer-up", JButton.class).doClick();
        });
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(model.canTrain()); assertFalse(model.error().isEmpty());
            named("move-layer-down", JButton.class).doClick();
        });
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(model.canTrain());
            named("feature-1", JCheckBox.class).doClick();
            assertFalse(model.canEditNetwork()); assertFalse(model.canTrain());
        });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(3, model.dataset().features().size()); assertEquals(3, model.layers().get(0).neurons());
            assertNull(find(view, "prediction-input-3"));
        });
    }

    @Test void rejectsInvalidUncommittedSpinnerTextWithoutStartingWork() throws Exception {
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            named("network-layers", JList.class).setSelectedIndex(1);
            JSpinner hidden = named("hidden-neurons", JSpinner.class);
            ((JSpinner.DefaultEditor) hidden.getEditor()).getTextField().setText("not a number");
            named("apply-network", JButton.class).doClick();
            assertFalse(model.busy()); assertTrue(model.error().contains("integer"));
            ((JSpinner.DefaultEditor) hidden.getEditor()).getTextField().setText("8");
        });
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            JSpinner epochs = named("training-epochs", JSpinner.class);
            ((JSpinner.DefaultEditor) epochs.getEditor()).getTextField().setText("invalid");
            named("train-model", JButton.class).doClick();
            assertFalse(model.busy()); assertTrue(model.error().contains("valid epochs"));
        });
    }

    @Test void zeroFeatureSelectionPresentsErrorAndCanBeRetried() throws Exception {
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> { for (int i = 0; i < 4; i++) named("feature-" + i, JCheckBox.class).doClick(); });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> { assertTrue(model.error().contains("at least one")); named("feature-0", JCheckBox.class).doClick(); });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> { assertEquals(1, model.dataset().features().size()); paint(view); });
    }

    @Test void savesAndReopensInAFreshWorkspaceThenRetrains() throws Exception {
        experimentFile = directory.resolve("experiment.json").toString();
        String rateText = "0" + DecimalFormatSymbols.getInstance().getDecimalSeparator() + "0175";
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(named("save-experiment", JButton.class).isEnabled());
            named("feature-1", JCheckBox.class).doClick();
        });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            named("network-layers", JList.class).setSelectedIndex(1);
            named("hidden-neurons", JSpinner.class).setValue(12);
        });
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            JSpinner epochs = named("training-epochs", JSpinner.class);
            ((JSpinner.DefaultEditor) epochs.getEditor()).getTextField().setText("25");
            JSpinner rate = named("training-rate", JSpinner.class);
            ((JSpinner.DefaultEditor) rate.getEditor()).getTextField().setText(rateText);
        });
        task("save-experiment");
        assertTrue(Files.isRegularFile(Path.of(experimentFile)));

        create();
        task("reopen-experiment");
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(3, model.dataset().features().size());
            assertFalse(named("feature-1", JCheckBox.class).isSelected());
            assertEquals(12, model.layers().get(1).neurons());
            assertEquals(25, named("training-epochs", JSpinner.class).getValue());
            JSpinner rate = named("training-rate", JSpinner.class);
            assertEquals(0.0175, rate.getValue());
            assertEquals(rateText, ((JSpinner.DefaultEditor) rate.getEditor()).getTextField().getText());
            assertFalse(named("predict-species", JButton.class).isEnabled());
            assertTrue(model.status().contains("before prediction"));
        });
        task("train-model");
        SwingUtilities.invokeAndWait(() -> assertTrue(named("predict-species", JButton.class).isEnabled()));
    }

    @Test void cancellationAndFileFailuresPreserveTheActiveTrainedExperiment() throws Exception {
        task("prepare-dataset"); task("apply-network"); task("train-model");
        SwingUtilities.invokeAndWait(() -> {
            named("save-experiment", JButton.class).doClick();
            named("reopen-experiment", JButton.class).doClick();
            assertFalse(model.busy());
            assertTrue(model.canPredict());
        });
        experimentFile = Files.writeString(directory.resolve("invalid.json"), "{}").toString();
        task("reopen-experiment");
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(model.error().isEmpty());
            assertTrue(model.canPredict());
        });
        task("predict-species");
        experimentFile = directory.resolve("missing").resolve("experiment.json").toString();
        task("save-experiment");
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(model.error().contains("Could not save"));
            assertTrue(model.canPredict());
        });
        assertFalse(Files.exists(Path.of(experimentFile)));
    }

    private static void paint(Container component) {
        component.setSize(1240, 720); layout(component);
        BufferedImage image = new BufferedImage(1240, 720, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try { component.paint(graphics); } finally { graphics.dispose(); }
    }

    private static void layout(Container container) {
        container.doLayout(); for (Component child : container.getComponents()) if (child instanceof Container nested) layout(nested);
    }
}

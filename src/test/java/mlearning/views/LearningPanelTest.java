package mlearning.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormatSymbols;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mlearning.data_access.IrisDatasetGateway;
import mlearning.data_access.JsonExperimentStore;
import mlearning.entities.LearningProject;
import mlearning.interface_adapter.LearningController;
import mlearning.interface_adapter.LearningViewModel;
import mlearning.use_case.build.BuildNetworkInteractor;
import mlearning.use_case.experiment.ExperimentInteractor;
import mlearning.use_case.predict.PredictClassInteractor;
import mlearning.use_case.prepare.PrepareDatasetInteractor;
import mlearning.use_case.train.NeuralNetworkTrainer;
import mlearning.use_case.train.TrainNetworkInteractor;

/** Exercises native Swing components and the real Java application without needing a display. */
class LearningPanelTest {
    @TempDir
    Path directory;
    private LearningViewModel model;
    private LearningPanel view;
    private String experimentFile;

    @BeforeEach
    void create() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final Workspace workspace = new Workspace(() -> experimentFile);
            model = workspace.model;
            view = workspace.view;
        });
    }

    @Test
    void completeSwingWorkflowUsesRealTrainingAndInvalidatesStaleResults() throws Exception {
        task("prepare-dataset");
        task("apply-network");
        task("train-model");
        SwingUtilities.invokeAndWait(() -> {
            final String accuracy = named("held-out-accuracy", JLabel.class).getText();
            assertTrue(Double.parseDouble(accuracy.substring(0, accuracy.indexOf('%'))) >= 85.0, accuracy);
            assertEquals(250, named("epoch-losses", JTable.class).getRowCount());
            named("workflow-tabs", JTabbedPane.class).setSelectedIndex(1);
            assertTrue(named("predict-species", JButton.class).isEnabled());
        });
        task("predict-species");
        SwingUtilities.invokeAndWait(this::verifyPredictionAndInvalidate);
    }

    private void verifyPredictionAndInvalidate() {
        assertEquals("setosa", model.prediction().label());
        assertTrue(named("prediction-result", JTextArea.class).getText().contains("setosa"));
        named("workflow-tabs", JTabbedPane.class).setSelectedIndex(0);
        // Paint both the loss chart and the block renderer in headless mode.
        paint(view);
        selectLayer(1);
        named("hidden-neurons", JSpinner.class).setValue(12);
        assertFalse(named("predict-species", JButton.class).isEnabled());
        assertFalse(named("train-model", JButton.class).isEnabled());
        assertNull(model.training());
    }

    @Test
    void editsReordersValidatesAndPreparesDifferentFeatures() throws Exception {
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(this::exerciseLayerEditor);
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(model.canTrain());
            assertFalse(model.error().isEmpty());
            click("move-layer-down");
        });
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(model.canTrain());
            named("feature-1", JCheckBox.class).doClick();
            assertFalse(model.canEditNetwork());
            assertFalse(model.canTrain());
        });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(3, model.dataset().features().size());
            assertEquals(3, model.layers().get(0).neurons());
            assertNull(find(view, "prediction-input-3"));
        });
    }

    private void exerciseLayerEditor() {
        click("add-dense");
        assertEquals(4, model.layers().size());
        named("hidden-activation", JComboBox.class).setSelectedItem("RELU");
        assertEquals("RELU", model.layers().get(2).activation());
        click("move-layer-up");
        assertEquals("RELU", model.layers().get(1).activation());
        click("remove-layer");
        assertEquals(3, model.layers().size());
        selectLayer(2);
        click("move-layer-up");
    }

    @Test
    void rejectsInvalidUncommittedSpinnerTextWithoutStartingWork() throws Exception {
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            selectLayer(1);
            spinnerEditor("hidden-neurons").setText("not a number");
            click("apply-network");
            assertFalse(model.busy());
            assertTrue(model.error().contains("integer"));
            spinnerEditor("hidden-neurons").setText("8");
        });
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            spinnerEditor("training-epochs").setText("invalid");
            click("train-model");
            assertFalse(model.busy());
            assertTrue(model.error().contains("valid epochs"));
        });
    }

    @Test
    void zeroFeatureSelectionPresentsErrorAndCanBeRetried() throws Exception {
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            for (int index = 0; index < 4; index++) {
                named("feature-" + index, JCheckBox.class).doClick();
            }
        });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(model.error().contains("at least one"));
            named("feature-0", JCheckBox.class).doClick();
        });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(1, model.dataset().features().size());
            paint(view);
        });
    }

    @Test
    void savesAndReopensInFreshWorkspaceThenRetrains() throws Exception {
        experimentFile = directory.resolve("experiment.json").toString();
        final String rateText = "0" + DecimalFormatSymbols.getInstance().getDecimalSeparator() + "0175";
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(named("save-experiment", JButton.class).isEnabled());
            named("feature-1", JCheckBox.class).doClick();
        });
        task("prepare-dataset");
        SwingUtilities.invokeAndWait(() -> {
            selectLayer(1);
            named("hidden-neurons", JSpinner.class).setValue(12);
        });
        task("apply-network");
        SwingUtilities.invokeAndWait(() -> {
            spinnerEditor("training-epochs").setText("25");
            spinnerEditor("training-rate").setText(rateText);
        });
        task("save-experiment");
        assertTrue(Files.isRegularFile(Path.of(experimentFile)));

        create();
        task("reopen-experiment");
        SwingUtilities.invokeAndWait(() -> verifyRestoredSettings(rateText));
        task("train-model");
        SwingUtilities.invokeAndWait(() -> assertTrue(named("predict-species", JButton.class).isEnabled()));
    }

    private void verifyRestoredSettings(String rateText) {
        assertEquals(3, model.dataset().features().size());
        assertFalse(named("feature-1", JCheckBox.class).isSelected());
        assertEquals(12, model.layers().get(1).neurons());
        assertEquals(25, named("training-epochs", JSpinner.class).getValue());
        assertEquals(0.0175, named("training-rate", JSpinner.class).getValue());
        assertEquals(rateText, spinnerEditor("training-rate").getText());
        assertFalse(named("predict-species", JButton.class).isEnabled());
        assertTrue(model.status().contains("before prediction"));
    }

    @Test
    void cancellationAndFileFailuresPreserveTheActiveTrainedExperiment() throws Exception {
        task("prepare-dataset");
        task("apply-network");
        task("train-model");
        SwingUtilities.invokeAndWait(() -> {
            click("save-experiment");
            click("reopen-experiment");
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

    private <T extends Component> T named(String name, Class<T> type) {
        return type.cast(find(view, name));
    }

    private void click(String name) {
        named(name, JButton.class).doClick();
    }

    private void selectLayer(int index) {
        named("network-layers", JList.class).setSelectedIndex(index);
    }

    private JTextField spinnerEditor(String name) {
        return ((JSpinner.DefaultEditor) named(name, JSpinner.class).getEditor()).getTextField();
    }

    private static Component find(Component component, String name) {
        Component found = null;
        if (name.equals(component.getName())) {
            found = component;
        }
        else if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                found = find(child, name);
                if (found != null) {
                    break;
                }
            }
        }
        return found;
    }

    private void task(String button) throws Exception {
        final CountDownLatch finished = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> clickTask(button, finished));
        assertTrue(finished.await(8, TimeUnit.SECONDS), "Timed out: " + button);
        SwingUtilities.invokeAndWait(() -> { });
    }

    private void clickTask(String button, CountDownLatch finished) {
        model.addListener(event -> {
            if (!model.busy()) {
                finished.countDown();
            }
        });
        assertTrue(named(button, JButton.class).isEnabled(), button);
        click(button);
    }

    private static void paint(Container component) {
        component.setSize(1240, 720);
        layout(component);
        final BufferedImage image = new BufferedImage(1240, 720, BufferedImage.TYPE_INT_RGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            component.paint(graphics);
        }
        finally {
            graphics.dispose();
        }
    }

    private static void layout(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) {
                layout(nested);
            }
        }
    }

    private static final class Workspace {
        private final LearningViewModel model = new LearningViewModel();
        private final LearningPanel view;

        Workspace(Supplier<String> file) {
            final LearningProject project = new LearningProject();
            final IrisDatasetGateway datasets = new IrisDatasetGateway();
            final LearningController controller = new LearningController(
                    new PrepareDatasetInteractor(project, datasets),
                    new BuildNetworkInteractor(project),
                    new TrainNetworkInteractor(project, new NeuralNetworkTrainer()),
                    new PredictClassInteractor(project),
                    new ExperimentInteractor(project, datasets, new JsonExperimentStore()),
                    model,
                    SwingUtilities::invokeLater);
            view = new LearningPanel(model, controller, new SwingTaskRunner(model), (parent, saving) -> file.get());
        }
    }
}

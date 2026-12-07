package mlearning.app;

import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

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
import mlearning.views.LearningPanel;
import mlearning.views.SwingAppearance;
import mlearning.views.SwingTaskRunner;

/**
 * Composition root: chooses concrete dependencies; the application has no web server or browser.
 */
public final class Main {
    private static final Dimension MINIMUM_WINDOW = new Dimension(1080, 700);
    private static final Dimension INITIAL_WINDOW = new Dimension(1240, 820);

    private Main() {
    }

    /**
     * Opens the Swing workspace on the event-dispatch thread.
     *
     * @param args unused command-line arguments
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::openWindow);
    }

    private static void openWindow() {
        SwingAppearance.install();
        final LearningPanel panel = createPanel();
        final JFrame frame = new JFrame("MLearning - Neural Network Playground");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(panel);
        frame.setMinimumSize(MINIMUM_WINDOW);
        frame.setSize(INITIAL_WINDOW);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        panel.start();
    }

    /**
     * Creates a fresh desktop workspace.
     *
     * @return workspace with its use-case dependencies wired
     */
    public static LearningPanel createPanel() {
        final LearningProject project = new LearningProject();
        final LearningViewModel model = new LearningViewModel();
        final IrisDatasetGateway datasets = new IrisDatasetGateway();
        final LearningController controller =
                new LearningController(
                        new PrepareDatasetInteractor(project, datasets),
                        new BuildNetworkInteractor(project),
                        new TrainNetworkInteractor(project, new NeuralNetworkTrainer()),
                        new PredictClassInteractor(project),
                        new ExperimentInteractor(project, datasets, new JsonExperimentStore()),
                        model,
                        SwingUtilities::invokeLater);
        return new LearningPanel(model, controller, new SwingTaskRunner(model));
    }
}

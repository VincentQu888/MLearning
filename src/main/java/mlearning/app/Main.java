package mlearning.app;

import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import mlearning.adapter.LearningController;
import mlearning.adapter.LearningViewModel;
import mlearning.desktop.LearningPanel;
import mlearning.desktop.SwingAppearance;
import mlearning.desktop.SwingTaskRunner;
import mlearning.entity.LearningProject;
import mlearning.infrastructure.IrisDatasetGateway;
import mlearning.infrastructure.JsonExperimentStore;
import mlearning.infrastructure.NeuralNetworkTrainer;
import mlearning.usecase.build.BuildNetworkInteractor;
import mlearning.usecase.experiment.ExperimentInteractor;
import mlearning.usecase.predict.PredictClassInteractor;
import mlearning.usecase.prepare.PrepareDatasetInteractor;
import mlearning.usecase.train.TrainNetworkInteractor;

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

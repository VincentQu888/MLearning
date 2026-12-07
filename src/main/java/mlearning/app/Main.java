package mlearning.app;

import mlearning.entity.LearningProject;
import mlearning.adapter.LearningController;
import mlearning.adapter.LearningViewModel;
import mlearning.desktop.LearningPanel;
import mlearning.desktop.SwingTaskRunner;
import mlearning.desktop.SwingAppearance;
import mlearning.infrastructure.IrisDatasetGateway;
import mlearning.infrastructure.JsonExperimentStore;
import mlearning.infrastructure.NeuralNetworkTrainer;
import mlearning.usecase.experiment.ExperimentInteractor;
import mlearning.usecase.prepare.PrepareDatasetInteractor;
import mlearning.usecase.build.BuildNetworkInteractor;
import mlearning.usecase.train.TrainNetworkInteractor;
import mlearning.usecase.predict.PredictClassInteractor;
import javax.swing.*;
import java.awt.Dimension;

/** Composition root: chooses concrete dependencies; the application has no web server or browser. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            SwingAppearance.install();
            LearningPanel panel = createPanel();
            JFrame frame = new JFrame("MLearning - Neural Network Playground");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(panel); frame.setMinimumSize(new Dimension(1080, 700));
            frame.setSize(1240, 820); frame.setLocationRelativeTo(null); frame.setVisible(true);
            panel.start();
        });
    }

    /** A fresh desktop workspace; also useful for headless Swing integration tests. */
    public static LearningPanel createPanel() {
        LearningProject project = new LearningProject();
        LearningViewModel model = new LearningViewModel();
        IrisDatasetGateway datasets = new IrisDatasetGateway();
        LearningController controller = new LearningController(
                new PrepareDatasetInteractor(project, datasets),
                new BuildNetworkInteractor(project), new TrainNetworkInteractor(project, new NeuralNetworkTrainer()),
                new PredictClassInteractor(project), new ExperimentInteractor(project, datasets, new JsonExperimentStore()),
                model, SwingUtilities::invokeLater);
        return new LearningPanel(model, controller, new SwingTaskRunner(model));
    }
}

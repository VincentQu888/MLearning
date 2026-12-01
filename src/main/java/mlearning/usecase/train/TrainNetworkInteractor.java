package mlearning.usecase.train;

import mlearning.entity.*;
import mlearning.usecase.*;

/** Coordinates training via an injected engine; edits are rejected while it runs. */
public final class TrainNetworkInteractor implements TrainNetwork {
    private final LearningProject project;
    private final TrainingEngine engine;

    public TrainNetworkInteractor(LearningProject project, TrainingEngine engine) {
        this.project = project;
        this.engine = engine;
    }

    @Override public void execute(Input input, OutputBoundary<Output> presenter) {
        Dataset dataset;
        ModelDefinition definition;
        TrainingSettings settings;
        try {
            settings = new TrainingSettings(input.epochs(), input.learningRate());
            synchronized (project) {
                project.requireIdle();
                dataset = project.dataset();
                definition = project.definition();
                project.beginTraining();
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            presenter.fail(exception.getMessage());
            return;
        }
        TrainingEngine.Result result;
        try {
            result = engine.train(dataset, definition, settings);
        } catch (RuntimeException exception) {
            synchronized (project) { project.finishTraining(null); }
            System.getLogger(getClass().getName()).log(System.Logger.Level.ERROR, "Training failed", exception);
            presenter.fail("Training failed. Try fewer neurons or a lower learning rate, then retry.");
            return;
        }
        synchronized (project) { project.finishTraining(result.model()); }
        presenter.present(new Output(result.losses(), result.accuracy(), result.trainingCount(),
                result.testCount(), TrainingSettings.SPLIT_SEED));
    }
}

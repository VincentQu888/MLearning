package mlearning.use_case.train;

import mlearning.entities.Dataset;
import mlearning.entities.LearningProject;
import mlearning.entities.ModelDefinition;
import mlearning.entities.TrainedModel;
import mlearning.entities.TrainingSettings;
import mlearning.use_case.OutputBoundary;
import mlearning.use_case.TrainingEngine;

/** Coordinates training via an injected engine; edits are rejected while it runs. */
public final class TrainNetworkInteractor implements TrainNetwork {
    private final LearningProject project;
    private final TrainingEngine engine;

    public TrainNetworkInteractor(LearningProject project, TrainingEngine engine) {
        this.project = project;
        this.engine = engine;
    }

    @Override
    public void execute(Input input, OutputBoundary<Output> presenter) {
        Run run = null;
        try {
            run = beginRun(input);
        }
        catch (IllegalArgumentException | IllegalStateException exception) {
            presenter.fail(exception.getMessage());
        }
        if (run != null) {
            final TrainingEngine.Result result = train(run);
            if (result == null) {
                presenter.fail("Training failed. Try fewer neurons or a lower learning rate, then retry.");
            }
            else {
                presenter.present(new Output(result.losses(), result.accuracy(), result.trainingCount(),
                        result.testCount(), TrainingSettings.SPLIT_SEED));
            }
        }
    }

    private Run beginRun(Input input) {
        final TrainingSettings settings = new TrainingSettings(input.epochs(), input.learningRate());
        synchronized (project) {
            project.requireIdle();
            final Run run = new Run(project.dataset(), project.definition(), settings);
            project.beginTraining();
            return run;
        }
    }

    private TrainingEngine.Result train(Run run) {
        TrainingEngine.Result result = null;
        TrainedModel model = null;
        try {
            result = engine.train(run.dataset(), run.definition(), run.settings());
            model = result.model();
        }
        catch (IllegalArgumentException | IllegalStateException | ArithmeticException exception) {
            System.getLogger(getClass().getName()).log(System.Logger.Level.ERROR, "Training failed", exception);
        }
        finally {
            synchronized (project) {
                project.finishTraining(model);
            }
        }
        return result;
    }

    private record Run(Dataset dataset, ModelDefinition definition, TrainingSettings settings) {
    }
}

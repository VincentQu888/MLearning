package mlearning.use_case.predict;

import java.util.Arrays;

import mlearning.entities.Dataset;
import mlearning.entities.LearningProject;
import mlearning.entities.TrainedModel;
import mlearning.use_case.OutputBoundary;

/** Validates a new example and predicts without changing the trained model. */
public final class PredictClassInteractor implements PredictClass {
    private static final double MAX_MEASUREMENT_MAGNITUDE = 10_000.0;
    private final LearningProject project;

    public PredictClassInteractor(LearningProject project) {
        this.project = project;
    }

    @Override
    public void execute(Input input, OutputBoundary<Output> presenter) {
        try {
            synchronized (project) {
                final TrainedModel model = project.trainedModel();
                final Dataset dataset = project.dataset();
                if (input.values() == null || input.values().size() != dataset.features().size()) {
                    throw new IllegalArgumentException(
                            "Supply one number for each selected input feature.");
                }
                final double[] values = new double[input.values().size()];
                for (int i = 0; i < values.length; i++) {
                    final Double value = input.values().get(i);
                    if (value == null
                            || !Double.isFinite(value)
                            || Math.abs(value) > MAX_MEASUREMENT_MAGNITUDE) {
                        throw new IllegalArgumentException(
                                "Input values must be finite numbers between -10000 and 10000.");
                    }
                    values[i] = value;
                }
                final double[] probabilities = model.predict(values);
                int best = 0;
                for (int i = 1; i < probabilities.length; i++) {
                    if (probabilities[i] > probabilities[best]) {
                        best = i;
                    }
                }
                presenter.present(
                        new Output(
                                dataset.classes().get(best),
                                dataset.classes(),
                                Arrays.stream(probabilities).boxed().toList()));
            }
        }
        catch (IllegalArgumentException | IllegalStateException exception) {
            presenter.fail(exception.getMessage());
        }
    }
}

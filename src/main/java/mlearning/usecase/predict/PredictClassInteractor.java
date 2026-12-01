package mlearning.usecase.predict;

import mlearning.entity.*;
import mlearning.usecase.OutputBoundary;
import java.util.Arrays;

/** Validates a new example and predicts without changing the trained model. */
public final class PredictClassInteractor implements PredictClass {
    private final LearningProject project;

    public PredictClassInteractor(LearningProject project) { this.project = project; }

    @Override public void execute(Input input, OutputBoundary<Output> presenter) {
        try {
            synchronized (project) {
                TrainedModel model = project.trainedModel();
                Dataset dataset = project.dataset();
                if (input.values() == null || input.values().size() != dataset.features().size()) {
                    throw new IllegalArgumentException("Supply one number for each selected input feature.");
                }
                double[] values = new double[input.values().size()];
                for (int i = 0; i < values.length; i++) {
                    Double value = input.values().get(i);
                    if (value == null || !Double.isFinite(value) || Math.abs(value) > 10000) {
                        throw new IllegalArgumentException("Input values must be finite numbers between -10000 and 10000.");
                    }
                    values[i] = value;
                }
                double[] probabilities = model.predict(values);
                int best = 0;
                for (int i = 1; i < probabilities.length; i++) {
                    if (probabilities[i] > probabilities[best]) { best = i; }
                }
                presenter.present(new Output(dataset.classes().get(best), dataset.classes(),
                        Arrays.stream(probabilities).boxed().toList()));
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            presenter.fail(exception.getMessage());
        }
    }
}

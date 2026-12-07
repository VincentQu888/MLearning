package mlearning.use_case.train;

import java.util.List;

import mlearning.entities.Dataset;
import mlearning.entities.ModelDefinition;
import mlearning.entities.TrainedModel;
import mlearning.entities.TrainingSettings;

/** Trains only on the training partition; results must include held-out evaluation. */
@FunctionalInterface
public interface TrainingEngine {
    /**
     * Fits the model and evaluates it on held-out examples.
     *
     * @param dataset prepared dataset
     * @param definition applied network
     * @param settings validated training settings
     * @return trained model and evaluation metrics
     */
    Result train(Dataset dataset, ModelDefinition definition, TrainingSettings settings);

    record Result(
            TrainedModel model,
            List<Double> losses,
            double accuracy,
            int trainingCount,
            int testCount) {
        public Result {
            losses = List.copyOf(losses);
        }
    }
}

package mlearning.usecase;

import mlearning.entity.*;
import java.util.List;

/** Trains only on the training partition; results must include held-out evaluation. */
@FunctionalInterface
public interface TrainingEngine {
    Result train(Dataset dataset, ModelDefinition definition, TrainingSettings settings);

    record Result(TrainedModel model, List<Double> losses, double accuracy, int trainingCount, int testCount) {
        public Result { losses = List.copyOf(losses); }
    }
}

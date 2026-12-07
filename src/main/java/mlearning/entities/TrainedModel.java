package mlearning.entities;

/**
 * Prediction capability independent of the training library or UI. Implementations must accept
 * exactly the trained feature order and return finite class probabilities in dataset class order,
 * summing to one.
 */
@FunctionalInterface
public interface TrainedModel {
    /**
     * Predicts class probabilities for a single example.
     *
     * @param inputs measurements in training feature order
     * @return probabilities in dataset class order
     */
    double[] predict(double[] inputs);
}

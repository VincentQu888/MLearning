package mlearning.use_case.predict;

import java.util.List;

import mlearning.use_case.OutputBoundary;

/** Input boundary for US4. Inputs must follow the prepared feature order. */
public interface PredictClass {
    /**
     * Predicts a class from measurements using the active trained model.
     *
     * @param input measurements in feature order
     * @param presenter receiver for the prediction or error
     */
    void execute(Input input, OutputBoundary<Output> presenter);

    record Input(List<Double> values) {
    }

    record Output(String label, List<String> classes, List<Double> probabilities) {
    }
}

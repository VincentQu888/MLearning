package mlearning.usecase.predict;

import mlearning.usecase.OutputBoundary;
import java.util.List;

/** Input boundary for US4. Inputs must follow the prepared feature order. */
public interface PredictClass {
    record Input(List<Double> values) { }
    record Output(String label, List<String> classes, List<Double> probabilities) { }
    void execute(Input input, OutputBoundary<Output> presenter);
}

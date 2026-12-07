package mlearning.use_case.train;

import java.util.List;

import mlearning.use_case.OutputBoundary;

/** Input boundary for US3. A run completes before this call returns. */
public interface TrainNetwork {
    /**
     * Trains and evaluates the active network before returning.
     *
     * @param input requested training settings
     * @param presenter receiver for the training result or error
     */
    void execute(Input input, OutputBoundary<Output> presenter);

    record Input(int epochs, double learningRate) {
    }

    record Output(
            List<Double> losses,
            double accuracy,
            int trainingCount,
            int testCount,
            int splitSeed) {
    }
}

package mlearning.usecase.train;

import mlearning.usecase.OutputBoundary;
import java.util.List;

/** Input boundary for US3. A run completes before this call returns. */
public interface TrainNetwork {
    record Input(int epochs, double learningRate) { }
    record Output(List<Double> losses, double accuracy, int trainingCount, int testCount, int splitSeed) { }
    void execute(Input input, OutputBoundary<Output> presenter);
}

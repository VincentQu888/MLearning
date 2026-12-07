package mlearning.use_case.build;

import java.util.List;

import mlearning.use_case.OutputBoundary;

/** Input boundary for US2. */
public interface BuildNetwork {
    /**
     * Validates and applies a network definition.
     *
     * @param input ordered draft layers
     * @param presenter receiver for the validation result or error
     */
    void execute(Input input, OutputBoundary<Output> presenter);

    record LayerData(String type, int neurons, String activation) {
    }

    record Input(List<LayerData> layers) {
    }

    record Output(int layerCount, int parameters) {
    }
}

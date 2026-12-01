package mlearning.usecase.build;

import mlearning.usecase.OutputBoundary;
import java.util.List;

/** Input boundary for US2. The ordered list defines the connections. */
public interface BuildNetwork {
    record LayerData(String type, int neurons, String activation) { }
    record Input(List<LayerData> layers) { }
    record Output(int layerCount, int parameters) { }
    void execute(Input input, OutputBoundary<Output> presenter);
}

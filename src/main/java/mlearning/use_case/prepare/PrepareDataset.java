package mlearning.use_case.prepare;

import java.util.List;

import mlearning.use_case.OutputBoundary;

/** Input boundary and simple data structures for US1. */
public interface PrepareDataset {
    /**
     * Loads the requested dataset and selects the features.
     *
     * @param input dataset source and ordered feature indices
     * @param presenter receiver for the dataset summary or error
     */
    void execute(Input input, OutputBoundary<Output> presenter);

    record Input(String source, List<Integer> features) {
    }

    record Row(List<Double> values, String label) {
    }

    record Output(
            String name,
            String source,
            List<String> features,
            List<String> classes,
            int count,
            List<Row> sample) {
    }
}

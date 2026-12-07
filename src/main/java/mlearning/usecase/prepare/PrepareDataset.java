package mlearning.usecase.prepare;

import mlearning.entity.Dataset;
import mlearning.usecase.OutputBoundary;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Input boundary and simple data structures for US1. */
public interface PrepareDataset {
    record Input(String source, List<Integer> features) { }
    record Row(List<Double> values, String label) { }
    record Output(String name, String source, List<String> features, List<String> classes,
                  int count, List<Row> sample) {
        public static Output from(Dataset dataset) {
            List<Row> sample = new ArrayList<>();
            // Show an example from each species, rather than only the first sorted rows.
            for (int label = 0; label < dataset.classes().size(); label++) {
                for (int row = 0; row < dataset.size(); row++) {
                    if (dataset.target(row) == label) {
                        sample.add(new Row(Arrays.stream(dataset.input(row)).boxed().toList(), dataset.classes().get(label)));
                        break;
                    }
                }
            }
            return new Output(dataset.name(), dataset.source(), dataset.features(), dataset.classes(), dataset.size(), List.copyOf(sample));
        }
    }
    void execute(Input input, OutputBoundary<Output> presenter);
}

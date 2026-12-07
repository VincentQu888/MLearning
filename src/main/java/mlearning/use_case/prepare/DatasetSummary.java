package mlearning.use_case.prepare;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import mlearning.entities.Dataset;

/** Builds the dataset summary shared by Prepare and Reopen. */
public final class DatasetSummary {
    private DatasetSummary() {
    }

    /**
     * Describes a prepared dataset and selects one sample per class.
     *
     * @param dataset prepared dataset
     * @return summary and sample rows
     */
    public static PrepareDataset.Output from(Dataset dataset) {
        final List<PrepareDataset.Row> sample = new ArrayList<>();
        for (int label = 0; label < dataset.classes().size(); label++) {
            for (int row = 0; row < dataset.size(); row++) {
                if (dataset.target(row) == label) {
                    sample.add(new PrepareDataset.Row(
                            Arrays.stream(dataset.input(row)).boxed().toList(),
                            dataset.classes().get(label)));
                    break;
                }
            }
        }
        return new PrepareDataset.Output(
                dataset.name(), dataset.source(), dataset.features(), dataset.classes(),
                dataset.size(), List.copyOf(sample));
    }
}

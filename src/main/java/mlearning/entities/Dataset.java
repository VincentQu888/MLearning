package mlearning.entities;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

public final class Dataset {
    private static final int MINIMUM_ROWS = 10;

    private final String name;
    private final String source;
    private final List<String> features;
    private final List<String> classes;
    private final double[][] inputs;
    private final int[] targets;

    public Dataset(
            String name,
            String source,
            List<String> features,
            List<String> classes,
            double[][] inputs,
            int[] targets) {
        validateShape(features, classes, inputs, targets);
        this.name = name;
        this.source = source;
        this.features = List.copyOf(features);
        this.classes = List.copyOf(classes);
        this.inputs = new double[inputs.length][];
        this.targets = targets.clone();
        for (int i = 0; i < inputs.length; i++) {
            if (inputs[i] == null
                    || inputs[i].length != features.size()
                    || targets[i] < 0
                    || targets[i] >= classes.size()) {
                throw new IllegalArgumentException(
                        "Dataset row dimensions or class labels are invalid.");
            }
            this.inputs[i] = inputs[i].clone();
            for (double value : inputs[i]) {
                if (!Double.isFinite(value)) {
                    throw new IllegalArgumentException("Dataset values must be finite numbers.");
                }
            }
        }
    }

    private static void validateShape(
            List<String> features, List<String> classes, double[][] inputs, int[] targets) {
        if (features == null
                || features.isEmpty()
                || classes == null
                || classes.size() < 2
                || inputs == null
                || targets == null
                || inputs.length != targets.length
                || inputs.length < MINIMUM_ROWS) {
            throw new IllegalArgumentException(
                    "Dataset must contain numeric features and labelled examples.");
        }
    }

    /**
     * Copies the dataset with the selected columns in the requested order.
     *
     * @param selected distinct feature indices
     * @return dataset containing the selected columns
     * @throws IllegalArgumentException if the selection is invalid
     */
    public Dataset selectFeatures(List<Integer> selected) {
        validateSelection(selected);
        final double[][] values = new double[size()][selected.size()];
        for (int row = 0; row < size(); row++) {
            for (int col = 0; col < selected.size(); col++) {
                values[row][col] = inputs[row][selected.get(col)];
            }
        }
        return new Dataset(
                name,
                source,
                selected.stream().map(features::get).toList(),
                classes,
                values,
                targets);
    }

    private void validateSelection(List<Integer> selected) {
        if (selected == null
                || selected.isEmpty()
                || selected.size() > features.size()
                || new HashSet<>(selected).size() != selected.size()) {
            throw new IllegalArgumentException("Select at least one feature, without duplicates.");
        }
        for (Integer index : selected) {
            if (index == null || index < 0 || index >= features.size()) {
                throw new IllegalArgumentException("Unknown input feature.");
            }
        }
    }

    /**
     * Returns the name of the dataset.
     *
     * @return dataset name
     */
    public String name() {
        return name;
    }

    /**
     * Returns the display label for the dataset source.
     *
     * @return source label
     */
    public String source() {
        return source;
    }

    /**
     * Returns the feature names in input order.
     *
     * @return ordered feature names
     */
    public List<String> features() {
        return features;
    }

    /**
     * Returns the class names in target-index order.
     *
     * @return ordered class names
     */
    public List<String> classes() {
        return classes;
    }

    /**
     * Returns the number of examples.
     *
     * @return row count
     */
    public int size() {
        return inputs.length;
    }

    /**
     * Copies the input values for one example.
     *
     * @param row zero-based example index
     * @return copy of the ordered input values
     */
    public double[] input(int row) {
        return inputs[row].clone();
    }

    /**
     * Returns the class index for one example.
     *
     * @param row zero-based example index
     * @return index into the class names
     */
    public int target(int row) {
        return targets[row];
    }

    /**
     * The curated source key and ordered feature columns, independent of the loaded rows.
     *
     * @param source curated dataset key
     * @param features ordered feature indices
     */
    public record Selection(String source, List<Integer> features) {
        public Selection {
            if (source == null || source.isBlank()) {
                throw new IllegalArgumentException("Choose a dataset source.");
            }
            if (features == null || features.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Select valid input features.");
            }
            features = List.copyOf(features);
        }
    }
}

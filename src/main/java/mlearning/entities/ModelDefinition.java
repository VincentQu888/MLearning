package mlearning.entities;

import java.util.List;
import java.util.Objects;

/**
 * A sequential network: one input, at most three hidden layers, one output.
 *
 * @param layers ordered connected layers
 * @param inputSize number of selected dataset features
 * @param outputSize number of dataset classes
 */
public record ModelDefinition(List<Layer> layers, int inputSize, int outputSize) {
    public static final int MAX_LAYERS = 5;

    public ModelDefinition {
        validateLayerCount(layers);
        layers = List.copyOf(layers);
        final Layer first = layers.get(0);
        final Layer last = layers.get(layers.size() - 1);
        if (first.type() != Layer.Type.INPUT
                || last.type() != Layer.Type.OUTPUT
                || first.neurons() != inputSize
                || last.neurons() != outputSize) {
            throw new IllegalArgumentException(
                    "Start with the dataset's input size and end with its number of classes.");
        }
        for (int i = 1; i < layers.size() - 1; i++) {
            if (layers.get(i).type() != Layer.Type.DENSE) {
                throw new IllegalArgumentException(
                        "Only hidden layers may appear between input and output.");
            }
        }
    }

    private static void validateLayerCount(List<Layer> layers) {
        if (layers == null
                || layers.size() < 2
                || layers.size() > MAX_LAYERS
                || layers.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                    "Connect one input, up to three hidden layers, and one output.");
        }
    }

    /**
     * Counts the weights and biases in the connected layers.
     *
     * @return number of trainable parameters
     */
    public int parameterCount() {
        int count = 0;
        for (int i = 1; i < layers.size(); i++) {
            count += (layers.get(i - 1).neurons() + 1) * layers.get(i).neurons();
        }
        return count;
    }
}

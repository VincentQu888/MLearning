package mlearning.infrastructure;

import mlearning.entity.*;
import mlearning.usecase.TrainingEngine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Small real SGD/backpropagation implementation for the bounded classroom network.
 * This adapter can be replaced with a library without changing the interactors.
 */
public final class NeuralNetworkTrainer implements TrainingEngine {
    @Override public Result train(Dataset dataset, ModelDefinition definition, TrainingSettings settings) {
        List<Integer> training = new ArrayList<>();
        List<Integer> testing = new ArrayList<>();
        Random splitRandom = new Random(TrainingSettings.SPLIT_SEED);
        for (int label = 0; label < dataset.classes().size(); label++) {
            List<Integer> group = new ArrayList<>();
            for (int row = 0; row < dataset.size(); row++) {
                if (dataset.target(row) == label) { group.add(row); }
            }
            if (group.size() < 2) { throw new IllegalArgumentException("Each class needs at least two examples."); }
            Collections.shuffle(group, splitRandom);
            int testSize = Math.max(1, group.size() / 5);
            testing.addAll(group.subList(0, testSize));
            training.addAll(group.subList(testSize, group.size()));
        }
        DenseNetwork model = new DenseNetwork(definition, dataset, training);
        List<Double> losses = new ArrayList<>();
        Random shuffleRandom = new Random(208);
        for (int epoch = 0; epoch < settings.epochs(); epoch++) {
            Collections.shuffle(training, shuffleRandom);
            for (int row : training) {
                model.learn(dataset.input(row), dataset.target(row), settings.learningRate());
            }
            double loss = 0;
            for (int row : training) {
                loss -= Math.log(Math.max(1e-15, model.predict(dataset.input(row))[dataset.target(row)]));
            }
            loss /= training.size();
            if (!Double.isFinite(loss)) { throw new IllegalStateException("Training diverged."); }
            losses.add(loss);
        }
        int correct = 0;
        for (int row : testing) {
            double[] probabilities = model.predict(dataset.input(row));
            int best = 0;
            for (int i = 1; i < probabilities.length; i++) {
                if (probabilities[i] > probabilities[best]) { best = i; }
            }
            if (best == dataset.target(row)) { correct++; }
        }
        return new Result(model, losses, (double) correct / testing.size(), training.size(), testing.size());
    }

    /** Weights are mutated only during training, then exposed through prediction only. */
    private static final class DenseNetwork implements TrainedModel {
        private final List<Layer> layers;
        private final double[][][] weights;
        private final double[][] biases;
        private final double[] mean;
        private final double[] deviation;

        private DenseNetwork(ModelDefinition definition, Dataset dataset, List<Integer> training) {
            layers = definition.layers();
            mean = new double[definition.inputSize()];
            deviation = new double[mean.length];
            for (int row : training) {
                double[] values = dataset.input(row);
                for (int i = 0; i < mean.length; i++) { mean[i] += values[i] / training.size(); }
            }
            for (int row : training) {
                double[] values = dataset.input(row);
                for (int i = 0; i < mean.length; i++) {
                    deviation[i] += Math.pow(values[i] - mean[i], 2) / training.size();
                }
            }
            for (int i = 0; i < mean.length; i++) {
                deviation[i] = Math.sqrt(deviation[i]);
                if (deviation[i] < 1e-12) { deviation[i] = 1; }
            }
            weights = new double[layers.size() - 1][][];
            biases = new double[weights.length][];
            Random random = new Random(209);
            for (int layer = 0; layer < weights.length; layer++) {
                int in = layers.get(layer).neurons();
                int out = layers.get(layer + 1).neurons();
                weights[layer] = new double[out][in];
                biases[layer] = new double[out];
                double scale = Math.sqrt(2.0 / (in + out));
                for (int j = 0; j < out; j++) {
                    for (int i = 0; i < in; i++) { weights[layer][j][i] = random.nextGaussian() * scale; }
                }
            }
        }

        private double[][] forward(double[] input) {
            if (input.length != mean.length) { throw new IllegalArgumentException("Wrong input dimension."); }
            double[][] activations = new double[layers.size()][];
            activations[0] = new double[input.length];
            for (int i = 0; i < input.length; i++) { activations[0][i] = (input[i] - mean[i]) / deviation[i]; }
            for (int layer = 0; layer < weights.length; layer++) {
                double[] values = biases[layer].clone();
                for (int j = 0; j < values.length; j++) {
                    for (int i = 0; i < activations[layer].length; i++) {
                        values[j] += weights[layer][j][i] * activations[layer][i];
                    }
                    if (layer < weights.length - 1) {
                        values[j] = layers.get(layer + 1).activation() == Layer.Activation.RELU
                                ? Math.max(0, values[j]) : Math.tanh(values[j]);
                    }
                }
                if (layer == weights.length - 1) {
                    double max = java.util.Arrays.stream(values).max().orElseThrow();
                    double sum = 0;
                    for (int j = 0; j < values.length; j++) { values[j] = Math.exp(values[j] - max); sum += values[j]; }
                    for (int j = 0; j < values.length; j++) { values[j] /= sum; }
                }
                activations[layer + 1] = values;
            }
            return activations;
        }

        @Override public double[] predict(double[] input) {
            return forward(input)[layers.size() - 1];
        }

        private void learn(double[] input, int target, double rate) {
            double[][] activations = forward(input);
            double[][] deltas = new double[weights.length][];
            int last = deltas.length - 1;
            deltas[last] = activations[activations.length - 1].clone();
            deltas[last][target] -= 1; // Softmax + cross-entropy derivative.
            for (int layer = last - 1; layer >= 0; layer--) {
                double[] current = activations[layer + 1];
                deltas[layer] = new double[current.length];
                for (int i = 0; i < current.length; i++) {
                    double gradient = 0;
                    for (int j = 0; j < deltas[layer + 1].length; j++) {
                        gradient += weights[layer + 1][j][i] * deltas[layer + 1][j];
                    }
                    double derivative = layers.get(layer + 1).activation() == Layer.Activation.RELU
                            ? (current[i] > 0 ? 1 : 0) : 1 - current[i] * current[i];
                    deltas[layer][i] = gradient * derivative;
                }
            }
            // Compute all deltas before updating any weights.
            for (int layer = 0; layer < weights.length; layer++) {
                for (int j = 0; j < weights[layer].length; j++) {
                    biases[layer][j] -= rate * deltas[layer][j];
                    for (int i = 0; i < weights[layer][j].length; i++) {
                        weights[layer][j][i] -= rate * deltas[layer][j] * activations[layer][i];
                    }
                }
            }
        }
    }
}

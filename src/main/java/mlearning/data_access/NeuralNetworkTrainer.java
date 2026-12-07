package mlearning.data_access;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import mlearning.entities.Dataset;
import mlearning.entities.Layer;
import mlearning.entities.ModelDefinition;
import mlearning.entities.TrainedModel;
import mlearning.entities.TrainingSettings;
import mlearning.use_case.TrainingEngine;

/**
 * Small real SGD/backpropagation implementation for the bounded classroom network. This adapter can
 * be replaced with a library without changing the interactors.
 */
public final class NeuralNetworkTrainer implements TrainingEngine {
    private static final int HELD_OUT_DIVISOR = 5;
    private static final int SHUFFLE_SEED = 208;
    private static final int INITIALIZATION_SEED = 209;
    private static final double MINIMUM_PROBABILITY = 1e-15;
    private static final double MINIMUM_DEVIATION = 1e-12;

    @Override
    public Result train(Dataset dataset, ModelDefinition definition, TrainingSettings settings) {
        final Split split = stratifiedSplit(dataset);
        final List<Integer> training = new ArrayList<>(split.training());
        final DenseNetwork model = new DenseNetwork(definition, dataset, training);
        final List<Double> losses = trainEpochs(dataset, settings, model, training);
        final double accuracy = evaluate(dataset, model, split.testing());
        return new Result(model, losses, accuracy, training.size(), split.testing().size());
    }

    private static Split stratifiedSplit(Dataset dataset) {
        final List<Integer> training = new ArrayList<>();
        final List<Integer> testing = new ArrayList<>();
        final Random splitRandom = new Random(TrainingSettings.SPLIT_SEED);
        for (int label = 0; label < dataset.classes().size(); label++) {
            final List<Integer> group = new ArrayList<>();
            for (int row = 0; row < dataset.size(); row++) {
                if (dataset.target(row) == label) {
                    group.add(row);
                }
            }
            if (group.size() < 2) {
                throw new IllegalArgumentException("Each class needs at least two examples.");
            }
            Collections.shuffle(group, splitRandom);
            final int testSize = Math.max(1, group.size() / HELD_OUT_DIVISOR);
            testing.addAll(group.subList(0, testSize));
            training.addAll(group.subList(testSize, group.size()));
        }
        return new Split(List.copyOf(training), List.copyOf(testing));
    }

    private static List<Double> trainEpochs(Dataset dataset, TrainingSettings settings,
            DenseNetwork model, List<Integer> training) {
        final List<Double> losses = new ArrayList<>();
        final Random shuffleRandom = new Random(SHUFFLE_SEED);
        for (int epoch = 0; epoch < settings.epochs(); epoch++) {
            Collections.shuffle(training, shuffleRandom);
            for (int row : training) {
                model.learn(dataset.input(row), dataset.target(row), settings.learningRate());
            }
            losses.add(meanTrainingLoss(dataset, model, training));
        }
        return losses;
    }

    private static double meanTrainingLoss(Dataset dataset, DenseNetwork model, List<Integer> training) {
        double loss = 0;
        for (int row : training) {
            final double correctClass = model.predict(dataset.input(row))[dataset.target(row)];
            loss -= Math.log(Math.max(MINIMUM_PROBABILITY, correctClass));
        }
        loss /= training.size();
        if (!Double.isFinite(loss)) {
            throw new IllegalStateException("Training diverged.");
        }
        return loss;
    }

    private static double evaluate(Dataset dataset, DenseNetwork model, List<Integer> testing) {
        int correct = 0;
        for (int row : testing) {
            final double[] probabilities = model.predict(dataset.input(row));
            int best = 0;
            for (int i = 1; i < probabilities.length; i++) {
                if (probabilities[i] > probabilities[best]) {
                    best = i;
                }
            }
            if (best == dataset.target(row)) {
                correct++;
            }
        }
        return (double) correct / testing.size();
    }

    private record Split(List<Integer> training, List<Integer> testing) {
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
                final double[] values = dataset.input(row);
                for (int i = 0; i < mean.length; i++) {
                    mean[i] += values[i] / training.size();
                }
            }
            for (int row : training) {
                final double[] values = dataset.input(row);
                for (int i = 0; i < mean.length; i++) {
                    deviation[i] += Math.pow(values[i] - mean[i], 2) / training.size();
                }
            }
            for (int i = 0; i < mean.length; i++) {
                deviation[i] = Math.sqrt(deviation[i]);
                if (deviation[i] < MINIMUM_DEVIATION) {
                    deviation[i] = 1;
                }
            }
            weights = new double[layers.size() - 1][][];
            biases = new double[weights.length][];
            final Random random = new Random(INITIALIZATION_SEED);
            for (int layer = 0; layer < weights.length; layer++) {
                final int in = layers.get(layer).neurons();
                final int out = layers.get(layer + 1).neurons();
                weights[layer] = new double[out][in];
                biases[layer] = new double[out];
                final double scale = Math.sqrt(2.0 / (in + out));
                for (int j = 0; j < out; j++) {
                    for (int i = 0; i < in; i++) {
                        weights[layer][j][i] = random.nextGaussian() * scale;
                    }
                }
            }
        }

        private double[][] forward(double[] input) {
            if (input.length != mean.length) {
                throw new IllegalArgumentException("Wrong input dimension.");
            }
            final double[][] activations = new double[layers.size()][];
            activations[0] = new double[input.length];
            for (int i = 0; i < input.length; i++) {
                activations[0][i] = (input[i] - mean[i]) / deviation[i];
            }
            for (int layer = 0; layer < weights.length; layer++) {
                final double[] values = activateLayer(layer, activations[layer]);
                if (layer == weights.length - 1) {
                    softmax(values);
                }
                activations[layer + 1] = values;
            }
            return activations;
        }

        private double[] activateLayer(int layer, double[] inputs) {
            final double[] values = biases[layer].clone();
            for (int neuron = 0; neuron < values.length; neuron++) {
                for (int input = 0; input < inputs.length; input++) {
                    values[neuron] += weights[layer][neuron][input] * inputs[input];
                }
                if (layer < weights.length - 1) {
                    values[neuron] = switch (layers.get(layer + 1).activation()) {
                        case RELU -> Math.max(0, values[neuron]);
                        default -> Math.tanh(values[neuron]);
                    };
                }
            }
            return values;
        }

        private static void softmax(double[] values) {
            final double max = Arrays.stream(values).max().orElseThrow();
            double sum = 0;
            for (int index = 0; index < values.length; index++) {
                values[index] = Math.exp(values[index] - max);
                sum += values[index];
            }
            for (int index = 0; index < values.length; index++) {
                values[index] /= sum;
            }
        }

        @Override
        public double[] predict(double[] input) {
            return forward(input)[layers.size() - 1];
        }

        private void learn(double[] input, int target, double rate) {
            final double[][] activations = forward(input);
            final double[][] deltas = new double[weights.length][];
            final int last = deltas.length - 1;
            deltas[last] = activations[activations.length - 1].clone();
            // Softmax + cross-entropy derivative.
            deltas[last][target] -= 1;
            for (int layer = last - 1; layer >= 0; layer--) {
                final double[] current = activations[layer + 1];
                deltas[layer] = new double[current.length];
                for (int i = 0; i < current.length; i++) {
                    double gradient = 0;
                    for (int j = 0; j < deltas[layer + 1].length; j++) {
                        gradient += weights[layer + 1][j][i] * deltas[layer + 1][j];
                    }
                    deltas[layer][i] = gradient * derivative(layers.get(layer + 1).activation(), current[i]);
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

        private static double derivative(Layer.Activation activation, double output) {
            double slope = 1 - output * output;
            if (activation == Layer.Activation.RELU) {
                slope = 0;
                if (output > 0) {
                    slope = 1;
                }
            }
            return slope;
        }
    }
}

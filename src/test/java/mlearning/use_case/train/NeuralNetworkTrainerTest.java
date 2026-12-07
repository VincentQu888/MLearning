package mlearning.use_case.train;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import mlearning.data_access.IrisDatasetGateway;
import mlearning.entities.Dataset;
import mlearning.entities.Layer;
import mlearning.entities.ModelDefinition;
import mlearning.entities.TrainingSettings;

class NeuralNetworkTrainerTest {
    @Test
    void learnsRealIrisAndReturnsNormalizedProbabilities() {
        final Dataset dataset =
                new IrisDatasetGateway().load("bundled").selectFeatures(List.of(0, 1, 2, 3));
        final ModelDefinition network =
                new ModelDefinition(
                        List.of(
                                new Layer(Layer.Type.INPUT, 4, Layer.Activation.NONE),
                                new Layer(Layer.Type.DENSE, 8, Layer.Activation.TANH),
                                new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.SOFTMAX)),
                        4,
                        3);
        final TrainingEngine.Result result =
                new NeuralNetworkTrainer().train(dataset, network, new TrainingSettings(250, 0.03));
        assertEquals(120, result.trainingCount());
        assertEquals(30, result.testCount());
        assertTrue(result.accuracy() >= 0.85, "Actual held-out accuracy: " + result.accuracy());
        assertTrue(result.losses().get(249) < result.losses().get(0));
        final double[] probabilities = result.model().predict(new double[] {5.1, 3.5, 1.4, 0.2});
        assertEquals(1.0, java.util.Arrays.stream(probabilities).sum(), 1e-9);
        assertTrue(probabilities[0] > 0.8);
        final TrainingEngine.Result repeated =
                new NeuralNetworkTrainer().train(dataset, network, new TrainingSettings(250, 0.03));
        assertEquals(
                result.losses(),
                repeated.losses(),
                "Fixed seeds should make experiments reproducible");
    }

    @Test
    void supportsLinearAndMultipleReluHiddenLayers() {
        final Dataset dataset = new IrisDatasetGateway().load("bundled");
        final Layer input = new Layer(Layer.Type.INPUT, 4, Layer.Activation.NONE);
        final Layer output = new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.SOFTMAX);
        for (List<Layer> layers
                : List.of(
                        List.of(input, output),
                        List.of(
                                input,
                                new Layer(Layer.Type.DENSE, 8, Layer.Activation.RELU),
                                new Layer(Layer.Type.DENSE, 6, Layer.Activation.RELU),
                                output))) {
            final TrainingEngine.Result result =
                    new NeuralNetworkTrainer()
                            .train(
                                    dataset,
                                    new ModelDefinition(layers, 4, 3),
                                    new TrainingSettings(150, 0.02));
            assertTrue(result.accuracy() >= 0.8);
            assertTrue(result.losses().stream().allMatch(Double::isFinite));
            assertThrows(
                    IllegalArgumentException.class, () -> result.model().predict(new double[] {1}));
        }
    }

    @Test
    void heldOutMeasurementsNeverAffectTrainingOrStandardization() {
        final Dataset original = new IrisDatasetGateway().load("bundled");
        final double[][] changed = new double[150][];
        final int[] targets = new int[150];
        for (int i = 0; i < 150; i++) {
            changed[i] = original.input(i);
            targets[i] = original.target(i);
        }
        final java.util.Random random = new java.util.Random(207);
        for (int label = 0; label < 3; label++) {
            final List<Integer> rows = new java.util.ArrayList<>();
            for (int i = 0; i < 150; i++) {
                if (targets[i] == label) {
                    rows.add(i);
                }
            }
            java.util.Collections.shuffle(rows, random);
            for (int row : rows.subList(0, 10)) {
                changed[row] = new double[] {999, -999, 999, -999};
            }
        }
        final Dataset modified =
                new Dataset(
                        "Changed test examples",
                        "test",
                        original.features(),
                        original.classes(),
                        changed,
                        targets);
        final ModelDefinition network =
                new ModelDefinition(
                        List.of(
                                new Layer(Layer.Type.INPUT, 4, Layer.Activation.NONE),
                                new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.SOFTMAX)),
                        4,
                        3);
        final NeuralNetworkTrainer trainer = new NeuralNetworkTrainer();
        assertEquals(
                trainer.train(original, network, new TrainingSettings(20, 0.03)).losses(),
                trainer.train(modified, network, new TrainingSettings(20, 0.03)).losses());
    }

    @Test
    void handlesConstantFeatureWithoutDivisionByZero() {
        final double[][] inputs = new double[10][1];
        final int[] labels = new int[] {0, 1, 0, 1, 0, 1, 0, 1, 0, 1};
        final Dataset data =
                new Dataset(
                        "constant", "test", List.of("constant"), List.of("a", "b"), inputs, labels);
        final ModelDefinition network =
                new ModelDefinition(
                        List.of(
                                new Layer(Layer.Type.INPUT, 1, Layer.Activation.NONE),
                                new Layer(Layer.Type.OUTPUT, 2, Layer.Activation.SOFTMAX)),
                        1,
                        2);
        final var result =
                new NeuralNetworkTrainer().train(data, network, new TrainingSettings(2, 0.03));
        assertTrue(result.losses().stream().allMatch(Double::isFinite));
    }

    @Test
    void rejectsUnsafeTrainingSettings() {
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(0, 0.03));
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(1001, 0.03));
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(20, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(20, 1.0));
    }
}

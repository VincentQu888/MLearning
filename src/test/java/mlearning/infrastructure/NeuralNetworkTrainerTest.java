package mlearning.infrastructure;

import mlearning.entity.*;
import mlearning.usecase.TrainingEngine;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class NeuralNetworkTrainerTest {
    @Test void learnsRealIrisAndReturnsNormalizedProbabilities() {
        Dataset dataset = new IrisDatasetGateway().load("bundled").selectFeatures(List.of(0, 1, 2, 3));
        ModelDefinition network = new ModelDefinition(List.of(
                new Layer(Layer.Type.INPUT, 4, Layer.Activation.NONE),
                new Layer(Layer.Type.DENSE, 8, Layer.Activation.TANH),
                new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.SOFTMAX)), 4, 3);
        TrainingEngine.Result result = new NeuralNetworkTrainer().train(dataset, network, new TrainingSettings(250, 0.03));
        assertEquals(120, result.trainingCount());
        assertEquals(30, result.testCount());
        assertTrue(result.accuracy() >= 0.85, "Actual held-out accuracy: " + result.accuracy());
        assertTrue(result.losses().get(249) < result.losses().get(0));
        double[] probabilities = result.model().predict(new double[]{5.1, 3.5, 1.4, 0.2});
        assertEquals(1.0, java.util.Arrays.stream(probabilities).sum(), 1e-9);
        assertTrue(probabilities[0] > 0.8);
        TrainingEngine.Result repeated = new NeuralNetworkTrainer().train(dataset, network, new TrainingSettings(250, 0.03));
        assertEquals(result.losses(), repeated.losses(), "Fixed seeds should make experiments reproducible");
    }

    @Test void supportsLinearAndMultipleReluHiddenLayers() {
        Dataset dataset = new IrisDatasetGateway().load("bundled");
        Layer input = new Layer(Layer.Type.INPUT, 4, Layer.Activation.NONE);
        Layer output = new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.SOFTMAX);
        for (List<Layer> layers : List.of(List.of(input, output), List.of(input,
                new Layer(Layer.Type.DENSE, 8, Layer.Activation.RELU),
                new Layer(Layer.Type.DENSE, 6, Layer.Activation.RELU), output))) {
            TrainingEngine.Result result = new NeuralNetworkTrainer().train(dataset,
                    new ModelDefinition(layers, 4, 3), new TrainingSettings(150, 0.02));
            assertTrue(result.accuracy() >= 0.8);
            assertTrue(result.losses().stream().allMatch(Double::isFinite));
            assertThrows(IllegalArgumentException.class, () -> result.model().predict(new double[]{1}));
        }
    }

    @Test void heldOutMeasurementsNeverAffectTrainingOrStandardization() {
        Dataset original = new IrisDatasetGateway().load("bundled");
        double[][] changed = new double[150][];
        int[] targets = new int[150];
        for (int i = 0; i < 150; i++) { changed[i] = original.input(i); targets[i] = original.target(i); }
        java.util.Random random = new java.util.Random(207);
        for (int label = 0; label < 3; label++) {
            List<Integer> rows = new java.util.ArrayList<>();
            for (int i = 0; i < 150; i++) if (targets[i] == label) rows.add(i);
            java.util.Collections.shuffle(rows, random);
            for (int row : rows.subList(0, 10)) changed[row] = new double[]{999, -999, 999, -999};
        }
        Dataset modified = new Dataset("Changed test examples", "test", original.features(), original.classes(), changed, targets);
        ModelDefinition network = new ModelDefinition(List.of(new Layer(Layer.Type.INPUT, 4, Layer.Activation.NONE),
                new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.SOFTMAX)), 4, 3);
        NeuralNetworkTrainer trainer = new NeuralNetworkTrainer();
        assertEquals(trainer.train(original, network, new TrainingSettings(20, 0.03)).losses(),
                trainer.train(modified, network, new TrainingSettings(20, 0.03)).losses());
    }

    @Test void handlesAConstantFeatureWithoutDivisionByZero() {
        double[][] inputs = new double[10][1];
        int[] labels = new int[]{0, 1, 0, 1, 0, 1, 0, 1, 0, 1};
        Dataset data = new Dataset("constant", "test", List.of("constant"), List.of("a", "b"), inputs, labels);
        ModelDefinition network = new ModelDefinition(List.of(new Layer(Layer.Type.INPUT, 1, Layer.Activation.NONE),
                new Layer(Layer.Type.OUTPUT, 2, Layer.Activation.SOFTMAX)), 1, 2);
        var result = new NeuralNetworkTrainer().train(data, network, new TrainingSettings(2, 0.03));
        assertTrue(result.losses().stream().allMatch(Double::isFinite));
    }

    @Test void rejectsUnsafeTrainingSettings() {
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(0, 0.03));
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(1001, 0.03));
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(20, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new TrainingSettings(20, 1.0));
    }
}

package mlearning.entities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class ModelDefinitionTest {
    private Layer input() {
        return new Layer(Layer.Type.INPUT, 4, Layer.Activation.NONE);
    }

    private Layer output() {
        return new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.SOFTMAX);
    }

    @Test
    void acceptsZeroOrSeveralHiddenLayers() {
        assertEquals(2, new ModelDefinition(List.of(input(), output()), 4, 3).layers().size());
        assertEquals(
                3,
                new ModelDefinition(
                                List.of(
                                        input(),
                                        new Layer(Layer.Type.DENSE, 8, Layer.Activation.TANH),
                                        output()),
                                4,
                                3)
                        .layers()
                        .size());
    }

    @Test
    void rejectsInvalidOrderDimensionsAndLimits() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ModelDefinition(List.of(output(), input()), 4, 3));
        assertThrows(
                IllegalArgumentException.class, () -> new ModelDefinition(List.of(input()), 4, 3));
        assertThrows(
                IllegalArgumentException.class,
                () -> new ModelDefinition(List.of(input(), output()), 2, 3));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Layer(Layer.Type.DENSE, 0, Layer.Activation.TANH));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Layer(Layer.Type.DENSE, 33, Layer.Activation.RELU));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Layer(Layer.Type.DENSE, 8, Layer.Activation.SOFTMAX));
        assertThrows(
                IllegalArgumentException.class, () -> new Layer(null, 8, Layer.Activation.TANH));
        assertThrows(IllegalArgumentException.class, () -> new Layer(Layer.Type.INPUT, 4, null));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Layer(Layer.Type.INPUT, 4, Layer.Activation.TANH));
        assertThrows(
                IllegalArgumentException.class,
                () -> new Layer(Layer.Type.OUTPUT, 3, Layer.Activation.NONE));
        assertThrows(IllegalArgumentException.class, () -> new ModelDefinition(null, 4, 3));
        assertThrows(
                IllegalArgumentException.class,
                () -> new ModelDefinition(java.util.Arrays.asList(input(), null, output()), 4, 3));
        assertThrows(
                IllegalArgumentException.class,
                () -> new ModelDefinition(List.of(input(), input(), output()), 4, 3));
        final List<Layer> tooManyLayers = List.of(input(), input(), input(), input(), input(), output());
        assertThrows(IllegalArgumentException.class, () -> new ModelDefinition(tooManyLayers, 4, 3));
        assertThrows(
                IllegalArgumentException.class,
                () -> new ModelDefinition(List.of(input(), output()), 4, 2));
    }
}

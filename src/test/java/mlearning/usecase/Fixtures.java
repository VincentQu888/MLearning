package mlearning.usecase;

import mlearning.entity.*;
import java.util.List;

/** In-memory substitutes: use-case tests need neither HTTP nor a training library. */
public final class Fixtures {
    private Fixtures() { }

    public static Dataset dataset() {
        double[][] values = new double[10][2];
        int[] labels = new int[10];
        for (int i = 0; i < 10; i++) { values[i] = new double[]{i, i + 1}; labels[i] = i % 2; }
        return new Dataset("Practice", "fake", List.of("x", "y"), List.of("a", "b"), values, labels);
    }

    public static LearningProject readyProject() {
        LearningProject project = new LearningProject();
        project.selectDataset(dataset(), new Dataset.Selection("fake", List.of(0, 1)));
        project.define(new ModelDefinition(List.of(new Layer(Layer.Type.INPUT, 2, Layer.Activation.NONE),
                new Layer(Layer.Type.OUTPUT, 2, Layer.Activation.SOFTMAX)), 2, 2));
        return project;
    }

    public static final class Capture<T> implements OutputBoundary<T> {
        public T result;
        public String error;
        @Override public void present(T result) { this.result = result; }
        @Override public void fail(String message) { error = message; }
    }
}

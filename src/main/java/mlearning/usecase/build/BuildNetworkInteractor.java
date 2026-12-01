package mlearning.usecase.build;

import mlearning.entity.*;
import mlearning.usecase.OutputBoundary;
import java.util.ArrayList;
import java.util.List;

/** Applies the network's rules without knowing how blocks are rendered. */
public final class BuildNetworkInteractor implements BuildNetwork {
    private final LearningProject project;

    public BuildNetworkInteractor(LearningProject project) { this.project = project; }

    @Override public void execute(Input input, OutputBoundary<Output> presenter) {
        try {
            synchronized (project) {
                project.requireIdle();
                Dataset dataset = project.dataset();
                project.clearDefinition();
                if (input.layers() == null || input.layers().size() < 2 || input.layers().size() > 5) {
                    throw new IllegalArgumentException("Use 2–5 connected layers: input, optional hidden layers, output.");
                }
                List<Layer> layers = new ArrayList<>();
                for (LayerData layer : input.layers()) {
                    if (layer == null || layer.type() == null || layer.activation() == null) {
                        throw new IllegalArgumentException("Every block needs a layer type and activation.");
                    }
                    try {
                        layers.add(new Layer(Layer.Type.valueOf(layer.type()), layer.neurons(),
                                Layer.Activation.valueOf(layer.activation())));
                    } catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException("Invalid block: " + exception.getMessage());
                    }
                }
                ModelDefinition definition = new ModelDefinition(layers, dataset.features().size(), dataset.classes().size());
                project.define(definition);
                presenter.present(new Output(layers.size(), definition.parameterCount()));
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            presenter.fail(exception.getMessage());
        }
    }
}

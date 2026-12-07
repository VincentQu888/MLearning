package mlearning.usecase.build;

import java.util.ArrayList;
import java.util.List;

import mlearning.entity.Dataset;
import mlearning.entity.Layer;
import mlearning.entity.LearningProject;
import mlearning.entity.ModelDefinition;
import mlearning.usecase.OutputBoundary;

/** Applies the network's rules. */
public final class BuildNetworkInteractor implements BuildNetwork {
    private final LearningProject project;

    public BuildNetworkInteractor(LearningProject project) {
        this.project = project;
    }

    @Override
    public void execute(Input input, OutputBoundary<Output> presenter) {
        try {
            synchronized (project) {
                project.requireIdle();
                final Dataset dataset = project.dataset();
                project.clearDefinition();
                if (input.layers() == null
                        || input.layers().size() < 2
                        || input.layers().size() > ModelDefinition.MAX_LAYERS) {
                    throw new IllegalArgumentException(
                            "Use 2-5 connected layers: input, optional hidden layers, output.");
                }
                final List<Layer> layers = new ArrayList<>();
                for (LayerData layer : input.layers()) {
                    if (layer == null || layer.type() == null || layer.activation() == null) {
                        throw new IllegalArgumentException(
                                "Every block needs a layer type and activation.");
                    }
                    try {
                        layers.add(
                                new Layer(
                                        Layer.Type.valueOf(layer.type()),
                                        layer.neurons(),
                                        Layer.Activation.valueOf(layer.activation())));
                    }
                    catch (IllegalArgumentException exception) {
                        throw new IllegalArgumentException(
                                "Invalid block: " + exception.getMessage());
                    }
                }
                final ModelDefinition definition =
                        new ModelDefinition(
                                layers, dataset.features().size(), dataset.classes().size());
                project.define(definition);
                presenter.present(new Output(layers.size(), definition.parameterCount()));
            }
        }
        catch (IllegalArgumentException | IllegalStateException exception) {
            presenter.fail(exception.getMessage());
        }
    }
}

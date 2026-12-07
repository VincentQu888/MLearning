package mlearning.use_case.experiment;

import mlearning.entities.Dataset;
import mlearning.entities.Layer;
import mlearning.entities.LearningProject;
import mlearning.entities.ModelDefinition;
import mlearning.entities.TrainingSettings;
import mlearning.use_case.DatasetGateway;
import mlearning.use_case.OutputBoundary;
import mlearning.use_case.build.BuildNetwork;
import mlearning.use_case.prepare.DatasetSummary;
import mlearning.use_case.prepare.PrepareDataset;
import mlearning.use_case.train.TrainNetwork;

/** Validates a reopened configuration before changing the active project. */
public final class ExperimentInteractor implements ExperimentFiles {
    private final LearningProject project;
    private final DatasetGateway datasets;
    private final ExperimentStore store;

    public ExperimentInteractor(
            LearningProject project, DatasetGateway datasets, ExperimentStore store) {
        this.project = project;
        this.datasets = datasets;
        this.store = store;
    }

    @Override
    public void save(SaveInput input, OutputBoundary<String> presenter) {
        boolean saved = false;
        try {
            final TrainingSettings settings =
                    new TrainingSettings(
                            input.settings().epochs(), input.settings().learningRate());
            final ExperimentStore.Configuration configuration;
            synchronized (project) {
                project.requireIdle();
                configuration =
                        new ExperimentStore.Configuration(
                                project.datasetSelection(),
                                project.definition().layers(),
                                settings);
            }
            store.save(input.file(), configuration);
            saved = true;
        }
        catch (IllegalArgumentException
                | IllegalStateException
                | ExperimentStore.AccessException exception) {
            presenter.fail(exception.getMessage());
        }
        if (saved) {
            presenter.present("Experiment saved.");
        }
    }

    @Override
    public void reopen(String file, OutputBoundary<Reopened> presenter) {
        Reopened reopened = null;
        try {
            synchronized (project) {
                project.requireIdle();
            }
            final ExperimentStore.Configuration configuration = store.load(file);
            final Dataset.Selection selection = configuration.dataset();
            final Dataset dataset =
                    datasets.load(selection.source()).selectFeatures(selection.features());
            final ModelDefinition definition =
                    new ModelDefinition(
                            configuration.layers(),
                            dataset.features().size(),
                            dataset.classes().size());
            final Reopened restored = describe(selection, dataset, definition, configuration.settings());
            synchronized (project) {
                project.selectDataset(dataset, selection);
                project.define(definition);
            }
            reopened = restored;
        }
        catch (IllegalArgumentException
                | IllegalStateException
                | DatasetGateway.AccessException
                | ExperimentStore.AccessException exception) {
            presenter.fail(exception.getMessage());
        }
        if (reopened != null) {
            presenter.present(reopened);
        }
    }

    private static Reopened describe(
            Dataset.Selection selection,
            Dataset dataset,
            ModelDefinition definition,
            TrainingSettings settings) {
        return new Reopened(
                new PrepareDataset.Input(selection.source(), selection.features()),
                DatasetSummary.from(dataset),
                definition.layers().stream().map(ExperimentInteractor::layerData).toList(),
                new BuildNetwork.Output(definition.layers().size(), definition.parameterCount()),
                new TrainNetwork.Input(settings.epochs(), settings.learningRate()));
    }

    private static BuildNetwork.LayerData layerData(Layer layer) {
        return new BuildNetwork.LayerData(layer.type().name(), layer.neurons(), layer.activation().name());
    }
}

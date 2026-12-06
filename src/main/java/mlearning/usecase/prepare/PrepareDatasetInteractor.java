package mlearning.usecase.prepare;

import mlearning.entity.*;
import mlearning.usecase.*;

/** Retrieves and validates data before atomically replacing the current selection. */
public final class PrepareDatasetInteractor implements PrepareDataset {
    private final LearningProject project;
    private final DatasetGateway gateway;

    public PrepareDatasetInteractor(LearningProject project, DatasetGateway gateway) {
        this.project = project;
        this.gateway = gateway;
    }

    @Override public void execute(Input input, OutputBoundary<Output> presenter) {
        try {
            synchronized (project) { project.requireIdle(); }
            Dataset.Selection selection = new Dataset.Selection(input.source(), input.features());
            Dataset dataset = gateway.load(selection.source()).selectFeatures(selection.features());
            Output output = Output.from(dataset);
            synchronized (project) { project.selectDataset(dataset, selection); }
            presenter.present(output);
        } catch (IllegalArgumentException | IllegalStateException | DatasetGateway.AccessException exception) {
            presenter.fail(exception.getMessage());
        }
    }
}

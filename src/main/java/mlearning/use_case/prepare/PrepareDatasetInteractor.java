package mlearning.use_case.prepare;

import mlearning.entities.Dataset;
import mlearning.entities.LearningProject;
import mlearning.use_case.DatasetGateway;
import mlearning.use_case.OutputBoundary;

/** Retrieves and validates data before atomically replacing the current selection. */
public final class PrepareDatasetInteractor implements PrepareDataset {
    private final LearningProject project;
    private final DatasetGateway gateway;

    public PrepareDatasetInteractor(LearningProject project, DatasetGateway gateway) {
        this.project = project;
        this.gateway = gateway;
    }

    @Override
    public void execute(Input input, OutputBoundary<Output> presenter) {
        try {
            synchronized (project) {
                project.requireIdle();
            }
            final Dataset.Selection selection =
                    new Dataset.Selection(input.source(), input.features());
            final Dataset dataset =
                    gateway.load(selection.source()).selectFeatures(selection.features());
            final Output output = DatasetSummary.from(dataset);
            synchronized (project) {
                project.selectDataset(dataset, selection);
            }
            presenter.present(output);
        }
        catch (IllegalArgumentException
                | IllegalStateException
                | DatasetGateway.AccessException exception) {
            presenter.fail(exception.getMessage());
        }
    }
}

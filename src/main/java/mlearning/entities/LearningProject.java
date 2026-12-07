package mlearning.entities;

/** One in-memory workspace. Use cases synchronize on this object for atomic changes. */
public final class LearningProject {
    private Dataset dataset;
    private Dataset.Selection datasetSelection;
    private ModelDefinition definition;
    private TrainedModel trainedModel;
    private boolean training;

    /**
     * Rejects operations that cannot run during training.
     *
     * @throws IllegalStateException if training is active
     */
    public void requireIdle() {
        if (training) {
            throw new IllegalStateException(
                    "Training is in progress. Wait before changing the project.");
        }
    }

    /**
     * Returns the current prepared dataset.
     *
     * @return prepared dataset
     * @throws IllegalStateException if no dataset is prepared
     */
    public Dataset dataset() {
        if (dataset == null) {
            throw new IllegalStateException("Prepare a dataset first.");
        }
        return dataset;
    }

    /**
     * Returns the source and feature selection for the prepared dataset.
     *
     * @return current dataset selection
     */
    public Dataset.Selection datasetSelection() {
        dataset();
        return datasetSelection;
    }

    /**
     * Returns the currently applied network definition.
     *
     * @return applied network
     * @throws IllegalStateException if no network is applied
     */
    public ModelDefinition definition() {
        if (definition == null) {
            throw new IllegalStateException("Apply a valid network first.");
        }
        return definition;
    }

    /**
     * Returns the trained model for the current experiment.
     *
     * @return trained model
     * @throws IllegalStateException if training is active or no model is available
     */
    public TrainedModel trainedModel() {
        requireIdle();
        if (trainedModel == null) {
            throw new IllegalStateException("Train the current network before making predictions.");
        }
        return trainedModel;
    }

    /**
     * Selects a dataset and clears the old definition and model.
     *
     * @param selected prepared dataset
     * @param selection curated source and ordered features
     */
    public void selectDataset(Dataset selected, Dataset.Selection selection) {
        requireIdle();
        dataset = selected;
        datasetSelection = selection;
        definition = null;
        trainedModel = null;
    }

    /** Discards the applied definition and its trained model. */
    public void clearDefinition() {
        requireIdle();
        definition = null;
        trainedModel = null;
    }

    /**
     * Applies a validated definition and discards the previous trained model.
     *
     * @param selected validated network definition
     */
    public void define(ModelDefinition selected) {
        requireIdle();
        definition = selected;
        trainedModel = null;
    }

    /** Marks the workspace as training and discards the old model. */
    public void beginTraining() {
        requireIdle();
        dataset();
        definition();
        trainedModel = null;
        training = true;
    }

    /**
     * Unlocks the workspace when the training attempt ends.
     *
     * @param model completed model, or null on failure
     */
    public void finishTraining(TrainedModel model) {
        trainedModel = model;
        training = false;
    }
}

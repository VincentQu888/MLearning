package mlearning.interface_adapter;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

import mlearning.use_case.build.BuildNetwork;
import mlearning.use_case.experiment.ExperimentFiles;
import mlearning.use_case.predict.PredictClass;
import mlearning.use_case.prepare.PrepareDataset;

/** Observable presentation state, not a domain entity. The desktop dispatcher owns its thread. */
public final class LearningViewModel {
    public static final int DEFAULT_HIDDEN_NEURONS = 8;
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private PrepareDataset.Output dataset;
    private List<BuildNetwork.LayerData> layers = List.of();
    private TrainingResult training;
    private PredictClass.Output prediction;
    private ExperimentFiles.Reopened reopened;
    private boolean busy;
    private boolean datasetDirty;
    private boolean applied;
    private String status = "Prepare the bundled Iris dataset to begin.";
    private String error = "";
    private String networkSummary = "Apply your design before training.";

    /**
     * Registers a listener for changes to presentation state.
     *
     * @param listener observer to notify
     */
    public void addListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    private void changed() {
        changes.firePropertyChange("state", null, null);
    }

    /**
     * Returns the prepared dataset summary.
     *
     * @return summary, or null before preparation
     */
    public PrepareDataset.Output dataset() {
        return dataset;
    }

    /**
     * Returns the current network draft.
     *
     * @return ordered draft layers
     */
    public List<BuildNetwork.LayerData> layers() {
        return layers;
    }

    /**
     * Returns the metrics for the current trained model.
     *
     * @return training results, or null if unavailable
     */
    public TrainingResult training() {
        return training;
    }

    /**
     * Returns the most recent prediction for the current model.
     *
     * @return prediction, or null if unavailable
     */
    public PredictClass.Output prediction() {
        return prediction;
    }

    /**
     * Returns the restored configuration associated with the current dataset.
     *
     * @return most recent reopen result, or null
     */
    public ExperimentFiles.Reopened reopened() {
        return reopened;
    }

    /**
     * Reports whether a background operation is running.
     *
     * @return true while an operation is active
     */
    public boolean busy() {
        return busy;
    }

    /**
     * Returns the status text displayed to the learner.
     *
     * @return workspace status message
     */
    public String status() {
        return status;
    }

    /**
     * Returns the most recent error message for the current task.
     *
     * @return error text, or an empty string
     */
    public String error() {
        return error;
    }

    /**
     * Returns the validation summary displayed by the network editor.
     *
     * @return network summary text
     */
    public String networkSummary() {
        return networkSummary;
    }

    /**
     * Checks whether the prepared dataset can be used to edit the network.
     *
     * @return true if the dataset is ready and the workspace is idle
     */
    public boolean canEditNetwork() {
        return !busy && dataset != null && !datasetDirty;
    }

    /**
     * Checks whether the active network has been applied.
     *
     * @return true if the applied network can be trained now
     */
    public boolean canTrain() {
        return canEditNetwork() && applied;
    }

    /**
     * Checks whether the active experiment has a trained model.
     *
     * @return true if a prediction can be requested now
     */
    public boolean canPredict() {
        return canTrain() && training != null;
    }

    /**
     * Marks the workspace busy and clears the prior error.
     *
     * @param message status text for the operation
     */
    public void beginTask(String message) {
        busy = true;
        error = "";
        status = message;
        changed();
    }

    /** Re-enables controls after a background operation finishes. */
    public void endTask() {
        busy = false;
        changed();
    }

    /**
     * Displays an error without replacing the current configuration.
     *
     * @param message reason the action failed
     */
    public void fail(String message) {
        error = message;
        status = "Action did not complete. " + message;
        changed();
    }

    /**
     * Displays the prepared dataset and initializes a matching draft network.
     *
     * @param result dataset summary and sample rows
     */
    public void datasetPrepared(PrepareDataset.Output result) {
        reopened = null;
        dataset = result;
        datasetDirty = false;
        layers =
                List.of(
                        new BuildNetwork.LayerData("INPUT", result.features().size(), "NONE"),
                        new BuildNetwork.LayerData("DENSE", DEFAULT_HIDDEN_NEURONS, "TANH"),
                        new BuildNetwork.LayerData("OUTPUT", result.classes().size(), "SOFTMAX"));
        invalidateTraining();
        applied = false;
        networkSummary = "Arrange the blocks, then apply the network.";
        status =
                result.count()
                        + " "
                        + result.name()
                        + " examples ready from "
                        + result.source()
                        + ".";
        changed();
    }

    /** Marks the current dataset selection as needing preparation. */
    public void datasetSelectionChanged() {
        datasetDirty = true;
        applied = false;
        invalidateTraining();
        status = "Selection changed. Prepare the dataset to apply these changes.";
        changed();
    }

    /**
     * Replaces the layer draft and clears results for the prior network.
     *
     * @param draft edited ordered layers
     */
    public void replaceLayers(List<BuildNetwork.LayerData> draft) {
        layers = List.copyOf(draft);
        applied = false;
        invalidateTraining();
        networkSummary = "Apply a valid network before training.";
        status = "Design changed. Apply the network before training.";
        changed();
    }

    /** Clears stale results before validating the draft network. */
    public void networkSubmitted() {
        applied = false;
        invalidateTraining();
        networkSummary = "Apply a valid network before training.";
        changed();
    }

    /**
     * Displays successful validation and enables training.
     *
     * @param result validated network summary
     */
    public void networkApplied(BuildNetwork.Output result) {
        applyNetwork(result);
        status = "Network applied. Ready to train.";
        changed();
    }

    private void applyNetwork(BuildNetwork.Output result) {
        applied = true;
        invalidateTraining();
        networkSummary =
                result.layerCount()
                        + " connected layers / "
                        + result.parameters()
                        + " trainable parameters";
    }

    /**
     * Displays the successful save confirmation.
     *
     * @param message save confirmation text
     */
    public void experimentSaved(String message) {
        status = message;
        changed();
    }

    /**
     * Restores the experiment display without training results.
     *
     * @param result restored dataset, network, and settings
     */
    public void experimentReopened(ExperimentFiles.Reopened result) {
        reopened = result;
        dataset = result.dataset();
        datasetDirty = false;
        layers = result.layers();
        applyNetwork(result.network());
        status = "Experiment reopened. Train the network before prediction.";
        changed();
    }

    /** Clears the previous metrics and prediction before training. */
    public void trainingStarted() {
        invalidateTraining();
        changed();
    }

    /**
     * Displays the new training results and clears the previous prediction.
     *
     * @param result display-ready metrics and split details
     * @param message completion status text
     */
    void trainingCompleted(TrainingResult result, String message) {
        training = result;
        prediction = null;
        status = message;
        changed();
    }

    /**
     * Displays the newly predicted class and probabilities.
     *
     * @param result prediction to display
     */
    public void predictionCompleted(PredictClass.Output result) {
        prediction = result;
        status = "Prediction: " + result.label() + ".";
        changed();
    }

    private void invalidateTraining() {
        training = null;
        prediction = null;
    }

    /**
     * Display text and chart points for one completed training run.
     *
     * @param accuracyText held-out accuracy label
     * @param lossText final training loss label
     * @param details training split and run details
     * @param losses chart points in epoch order
     * @param epochLossText formatted losses for the table in epoch order
     */
    public record TrainingResult(
            String accuracyText, String lossText, String details,
            List<Double> losses, List<String> epochLossText) {
    }
}

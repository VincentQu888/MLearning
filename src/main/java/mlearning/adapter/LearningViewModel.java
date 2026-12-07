package mlearning.adapter;

import mlearning.usecase.build.BuildNetwork;
import mlearning.usecase.experiment.ExperimentFiles;
import mlearning.usecase.predict.PredictClass;
import mlearning.usecase.prepare.PrepareDataset;
import mlearning.usecase.train.TrainNetwork;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

/** Observable presentation state, not a domain entity. The desktop dispatcher owns its thread. */
public final class LearningViewModel {
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private PrepareDataset.Output dataset;
    private List<BuildNetwork.LayerData> layers = List.of();
    private TrainNetwork.Output training;
    private PredictClass.Output prediction;
    private ExperimentFiles.Reopened reopened;
    private boolean busy;
    private boolean datasetDirty;
    private boolean applied;
    private String status = "Prepare the bundled Iris dataset to begin.";
    private String error = "";
    private String networkSummary = "Apply your design before training.";

    public void addListener(PropertyChangeListener listener) { changes.addPropertyChangeListener(listener); }
    private void changed() { changes.firePropertyChange("state", null, null); }
    public PrepareDataset.Output dataset() { return dataset; }
    public List<BuildNetwork.LayerData> layers() { return layers; }
    public TrainNetwork.Output training() { return training; }
    public PredictClass.Output prediction() { return prediction; }
    public ExperimentFiles.Reopened reopened() { return reopened; }
    public boolean busy() { return busy; }
    public String status() { return status; }
    public String error() { return error; }
    public String networkSummary() { return networkSummary; }
    public boolean canEditNetwork() { return !busy && dataset != null && !datasetDirty; }
    public boolean canTrain() { return canEditNetwork() && applied; }
    public boolean canPredict() { return canTrain() && training != null; }

    public void beginTask(String message) { busy = true; error = ""; status = message; changed(); }
    public void endTask() { busy = false; changed(); }
    public void fail(String message) { error = message; status = "Action did not complete. " + message; changed(); }

    public void datasetPrepared(PrepareDataset.Output result) {
        reopened = null;
        dataset = result;
        datasetDirty = false;
        layers = List.of(new BuildNetwork.LayerData("INPUT", result.features().size(), "NONE"),
                new BuildNetwork.LayerData("DENSE", 8, "TANH"),
                new BuildNetwork.LayerData("OUTPUT", result.classes().size(), "SOFTMAX"));
        invalidateTraining();
        applied = false;
        networkSummary = "Arrange the blocks, then apply the network.";
        status = result.count() + " " + result.name() + " examples ready from " + result.source() + ".";
        changed();
    }

    public void datasetSelectionChanged() {
        datasetDirty = true;
        applied = false;
        invalidateTraining();
        status = "Selection changed. Prepare the dataset to apply these changes.";
        changed();
    }

    public void replaceLayers(List<BuildNetwork.LayerData> draft) {
        layers = List.copyOf(draft);
        applied = false;
        invalidateTraining();
        networkSummary = "Apply a valid network before training.";
        status = "Design changed. Apply the network before training.";
        changed();
    }

    public void networkSubmitted() {
        applied = false;
        invalidateTraining();
        networkSummary = "Apply a valid network before training.";
        changed();
    }

    public void networkApplied(BuildNetwork.Output result) {
        applyNetwork(result);
        status = "Network applied. Ready to train.";
        changed();
    }

    private void applyNetwork(BuildNetwork.Output result) {
        applied = true;
        invalidateTraining();
        networkSummary = result.layerCount() + " connected layers / " + result.parameters() + " trainable parameters";
    }

    public void experimentSaved(String message) { status = message; changed(); }

    public void experimentReopened(ExperimentFiles.Reopened result) {
        reopened = result;
        dataset = result.dataset();
        datasetDirty = false;
        layers = result.layers();
        applyNetwork(result.network());
        status = "Experiment reopened. Train the network before prediction.";
        changed();
    }

    public void trainingStarted() { invalidateTraining(); changed(); }

    public void trainingCompleted(TrainNetwork.Output result) {
        training = result;
        prediction = null;
        status = String.format(java.util.Locale.ROOT, "Training complete. Held-out accuracy: %.1f%%. Try a prediction.", result.accuracy() * 100);
        changed();
    }

    public void predictionCompleted(PredictClass.Output result) {
        prediction = result;
        status = "Prediction: " + result.label() + ".";
        changed();
    }

    private void invalidateTraining() { training = null; prediction = null; }
}

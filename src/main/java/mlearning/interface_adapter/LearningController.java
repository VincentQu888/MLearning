package mlearning.interface_adapter;

import java.util.List;
import java.util.concurrent.Executor;

import mlearning.use_case.build.BuildNetwork;
import mlearning.use_case.experiment.ExperimentFiles;
import mlearning.use_case.predict.PredictClass;
import mlearning.use_case.prepare.PrepareDataset;
import mlearning.use_case.train.TrainNetwork;

/** Translates desktop values to input data. Depends on boundaries, not interactors or Swing. */
public final class LearningController {
    private final PrepareDataset prepare;
    private final BuildNetwork build;
    private final TrainNetwork train;
    private final PredictClass predict;
    private final ExperimentFiles experiments;
    private final LearningViewModel model;
    private final Executor dispatcher;

    public LearningController(
            PrepareDataset prepare,
            BuildNetwork build,
            TrainNetwork train,
            PredictClass predict,
            ExperimentFiles experiments,
            LearningViewModel model,
            Executor dispatcher) {
        this.prepare = prepare;
        this.build = build;
        this.train = train;
        this.predict = predict;
        this.experiments = experiments;
        this.model = model;
        this.dispatcher = dispatcher;
    }

    /**
     * Requests a curated dataset with the selected inputs.
     *
     * @param source curated dataset key
     * @param features ordered feature indices
     */
    public void prepare(String source, List<Integer> features) {
        prepare.execute(
                new PrepareDataset.Input(source, List.copyOf(features)),
                new CallbackPresenter<>(model::datasetPrepared, model::fail, dispatcher));
    }

    /** Applies the edited network to the active dataset. */
    public void build() {
        final BuildNetwork.Input input = new BuildNetwork.Input(model.layers());
        dispatcher.execute(model::networkSubmitted);
        build.execute(
                input, new CallbackPresenter<>(model::networkApplied, model::fail, dispatcher));
    }

    /**
     * Trains the applied network with the supplied settings.
     *
     * @param epochs number of training passes
     * @param learningRate optimizer step size
     */
    public void train(int epochs, double learningRate) {
        dispatcher.execute(model::trainingStarted);
        train.execute(
                new TrainNetwork.Input(epochs, learningRate),
                new TrainingPresenter(model, dispatcher));
    }

    /**
     * Requests a prediction for measurements in dataset feature order.
     *
     * @param values ordered measurements
     */
    public void predict(List<Double> values) {
        predict.execute(
                new PredictClass.Input(List.copyOf(values)),
                new CallbackPresenter<>(model::predictionCompleted, model::fail, dispatcher));
    }

    /**
     * Saves the active experiment configuration.
     *
     * @param file destination path
     * @param epochs number of training passes
     * @param learningRate optimizer step size
     */
    public void saveExperiment(String file, int epochs, double learningRate) {
        experiments.save(
                new ExperimentFiles.SaveInput(file, new TrainNetwork.Input(epochs, learningRate)),
                new CallbackPresenter<>(model::experimentSaved, model::fail, dispatcher));
    }

    /**
     * Attempts to restore a saved experiment configuration.
     *
     * @param file experiment file path
     */
    public void reopenExperiment(String file) {
        experiments.reopen(
                file, new CallbackPresenter<>(model::experimentReopened, model::fail, dispatcher));
    }
}

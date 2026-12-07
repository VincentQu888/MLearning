package mlearning.adapter;

import mlearning.usecase.prepare.PrepareDataset;
import mlearning.usecase.build.BuildNetwork;
import mlearning.usecase.experiment.ExperimentFiles;
import mlearning.usecase.train.TrainNetwork;
import mlearning.usecase.predict.PredictClass;
import java.util.List;
import java.util.concurrent.Executor;

/** Translates desktop values to input data. Depends on boundaries, not interactors or Swing. */
public final class LearningController {
    private final PrepareDataset prepare;
    private final BuildNetwork build;
    private final TrainNetwork train;
    private final PredictClass predict;
    private final ExperimentFiles experiments;
    private final LearningViewModel model;
    private final Executor dispatcher;

    public LearningController(PrepareDataset prepare, BuildNetwork build, TrainNetwork train, PredictClass predict,
                              ExperimentFiles experiments, LearningViewModel model, Executor dispatcher) {
        this.prepare = prepare;
        this.build = build;
        this.train = train;
        this.predict = predict;
        this.experiments = experiments;
        this.model = model;
        this.dispatcher = dispatcher;
    }

    public void prepare(String source, List<Integer> features) {
        prepare.execute(new PrepareDataset.Input(source, List.copyOf(features)),
                new CallbackPresenter<>(model::datasetPrepared, model::fail, dispatcher));
    }

    public void build() {
        BuildNetwork.Input input = new BuildNetwork.Input(model.layers());
        dispatcher.execute(model::networkSubmitted);
        build.execute(input, new CallbackPresenter<>(model::networkApplied, model::fail, dispatcher));
    }

    public void train(int epochs, double learningRate) {
        dispatcher.execute(model::trainingStarted);
        train.execute(new TrainNetwork.Input(epochs, learningRate),
                new CallbackPresenter<>(model::trainingCompleted, model::fail, dispatcher));
    }

    public void predict(List<Double> values) {
        predict.execute(new PredictClass.Input(List.copyOf(values)),
                new CallbackPresenter<>(model::predictionCompleted, model::fail, dispatcher));
    }

    public void saveExperiment(String file, TrainNetwork.Input settings) {
        experiments.save(new ExperimentFiles.SaveInput(file, settings),
                new CallbackPresenter<>(model::experimentSaved, model::fail, dispatcher));
    }

    public void reopenExperiment(String file) {
        experiments.reopen(file, new CallbackPresenter<>(model::experimentReopened, model::fail, dispatcher));
    }
}

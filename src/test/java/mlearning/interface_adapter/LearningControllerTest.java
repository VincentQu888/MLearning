package mlearning.interface_adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import mlearning.use_case.OutputBoundary;
import mlearning.use_case.build.BuildNetwork;
import mlearning.use_case.experiment.ExperimentFiles;
import mlearning.use_case.predict.PredictClass;
import mlearning.use_case.prepare.PrepareDataset;
import mlearning.use_case.train.TrainNetwork;

class LearningControllerTest {
    @Test
    void translatesSwingValuesIntoUseCaseInputsAndPresentsResults() {
        final LearningViewModel model = new LearningViewModel();
        final PrepareDataset prepare =
                (input, output) -> {
                    assertEquals("bundled", input.source());
                    assertEquals(List.of(0, 1), input.features());
                    output.present(LearningViewModelTest.dataset());
                };
        final BuildNetwork build =
                (input, output) -> {
                    assertEquals(3, input.layers().size());
                    output.present(new BuildNetwork.Output(3, 22));
                };
        final TrainNetwork train =
                (input, output) -> {
                    assertEquals(20, input.epochs());
                    assertEquals(0.03, input.learningRate());
                    output.present(new TrainNetwork.Output(List.of(0.2), 0.9, 8, 2, 207));
                };
        final PredictClass predict =
                (input, output) -> {
                    assertEquals(List.of(1.0, 2.0), input.values());
                    output.present(
                            new PredictClass.Output("a", List.of("a", "b"), List.of(0.9, 0.1)));
                };
        final TrainNetwork.Input settings = new TrainNetwork.Input(20, 0.03);
        final ExperimentFiles experiments =
                new ExperimentFiles() {
                    @Override
                    public void save(SaveInput input, OutputBoundary<String> output) {
                        assertEquals(new SaveInput("experiment.json", settings), input);
                        output.present("Experiment saved.");
                    }

                    @Override
                    public void reopen(String file, OutputBoundary<Reopened> output) {
                        assertEquals("invalid.json", file);
                        output.fail("Invalid experiment.");
                    }
                };
        final LearningController controller =
                new LearningController(
                        prepare, build, train, predict, experiments, model, Runnable::run);
        controller.prepare("bundled", List.of(0, 1));
        controller.build();
        controller.train(20, 0.03);
        assertEquals("90.0% accuracy", model.training().accuracyText());
        assertEquals("Final training loss: 0.2000", model.training().lossText());
        assertEquals(List.of("0.200000"), model.training().epochLossText());
        assertEquals("8 training / 2 test examples.\n1 epochs.", model.training().details());
        assertEquals("Training complete. Accuracy: 90.0%. Try a prediction.", model.status());
        controller.predict(List.of(1.0, 2.0));
        assertEquals("a", model.prediction().label());
        controller.saveExperiment("experiment.json", 20, 0.03);
        assertEquals("Experiment saved.", model.status());
        controller.reopenExperiment("invalid.json");
        assertEquals("Invalid experiment.", model.error());
        assertTrue(model.canPredict());
    }

    @Test
    void presenterUsesInjectedUiDispatcherForSuccessAndFailure() {
        final List<Runnable> uiQueue = new ArrayList<>();
        final List<String> results = new ArrayList<>();
        final CallbackPresenter<String> presenter =
                new CallbackPresenter<>(results::add, results::add, uiQueue::add);
        presenter.present("success");
        presenter.fail("failure");
        assertTrue(results.isEmpty());
        uiQueue.forEach(Runnable::run);
        assertEquals(List.of("success", "failure"), results);
    }
}

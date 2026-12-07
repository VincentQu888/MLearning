package mlearning.adapter;

import mlearning.usecase.OutputBoundary;
import mlearning.usecase.build.BuildNetwork;
import mlearning.usecase.experiment.ExperimentFiles;
import mlearning.usecase.predict.PredictClass;
import mlearning.usecase.prepare.PrepareDataset;
import mlearning.usecase.train.TrainNetwork;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class LearningControllerTest {
    @Test void translatesSwingValuesIntoUseCaseInputsAndPresentsResults() {
        LearningViewModel model = new LearningViewModel();
        PrepareDataset prepare = (input, output) -> {
            assertEquals("bundled", input.source()); assertEquals(List.of(0, 1), input.features());
            output.present(LearningViewModelTest.dataset());
        };
        BuildNetwork build = (input, output) -> {
            assertEquals(3, input.layers().size()); output.present(new BuildNetwork.Output(3, 22));
        };
        TrainNetwork train = (input, output) -> {
            assertEquals(20, input.epochs()); assertEquals(0.03, input.learningRate());
            output.present(new TrainNetwork.Output(List.of(0.2), 0.9, 8, 2, 207));
        };
        PredictClass predict = (input, output) -> {
            assertEquals(List.of(1.0, 2.0), input.values());
            output.present(new PredictClass.Output("a", List.of("a", "b"), List.of(0.9, 0.1)));
        };
        TrainNetwork.Input settings = new TrainNetwork.Input(20, 0.03);
        ExperimentFiles experiments = new ExperimentFiles() {
            @Override public void save(SaveInput input, OutputBoundary<String> output) {
                assertEquals(new SaveInput("experiment.json", settings), input);
                output.present("Experiment saved.");
            }
            @Override public void reopen(String file, OutputBoundary<Reopened> output) {
                assertEquals("invalid.json", file);
                output.fail("Invalid experiment.");
            }
        };
        LearningController controller = new LearningController(prepare, build, train, predict, experiments, model, Runnable::run);
        controller.prepare("bundled", List.of(0, 1)); controller.build(); controller.train(20, 0.03);
        controller.predict(List.of(1.0, 2.0));
        assertEquals("a", model.prediction().label());
        controller.saveExperiment("experiment.json", settings);
        assertEquals("Experiment saved.", model.status());
        controller.reopenExperiment("invalid.json");
        assertEquals("Invalid experiment.", model.error());
        assertTrue(model.canPredict());
    }

    @Test void presenterUsesInjectedUiDispatcherForSuccessAndFailure() {
        List<Runnable> uiQueue = new ArrayList<>();
        List<String> results = new ArrayList<>();
        CallbackPresenter<String> presenter = new CallbackPresenter<>(results::add, results::add, uiQueue::add);
        presenter.present("success"); presenter.fail("failure");
        assertTrue(results.isEmpty());
        uiQueue.forEach(Runnable::run);
        assertEquals(List.of("success", "failure"), results);
    }
}

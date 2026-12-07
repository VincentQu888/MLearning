package mlearning.usecase;

import mlearning.entity.*;
import mlearning.usecase.train.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static mlearning.usecase.Fixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class TrainNetworkInteractorTest {
    private TrainingEngine.Result result() {
        return new TrainingEngine.Result(values -> new double[]{0.9, 0.1}, List.of(0.5, 0.2), 0.9, 8, 2);
    }

    @Test void passesSettingsAndPresentsHeldOutResults() {
        LearningProject project = readyProject();
        TrainingEngine engine = (data, definition, settings) -> {
            assertEquals(2, settings.epochs());
            assertEquals(0.03, settings.learningRate());
            return result();
        };
        Capture<TrainNetwork.Output> output = new Capture<>();
        new TrainNetworkInteractor(project, engine).execute(new TrainNetwork.Input(2, 0.03), output);
        assertEquals(0.9, output.result.accuracy());
        assertEquals(207, output.result.splitSeed());
        assertNotNull(project.trainedModel());
    }

    @Test void rejectsInvalidSettingsAndMissingSetup() {
        Capture<TrainNetwork.Output> output = new Capture<>();
        TrainNetwork useCase = new TrainNetworkInteractor(new LearningProject(), (a, b, c) -> fail("Do not train"));
        useCase.execute(new TrainNetwork.Input(0, 0.03), output);
        assertTrue(output.error.contains("Epochs"));
        useCase.execute(new TrainNetwork.Input(2, 0.03), output);
        assertTrue(output.error.contains("dataset"));
    }

    @Test void failedRunCannotExposePartiallyTrainedModelAndCanBeRetried() {
        LearningProject project = readyProject(); project.finishTraining(values -> new double[]{0.9, 0.1});
        Capture<TrainNetwork.Output> output = new Capture<>();
        new TrainNetworkInteractor(project, (a, b, c) -> { throw new IllegalStateException("Example engine failure"); })
                .execute(new TrainNetwork.Input(2, 0.03), output);
        assertTrue(output.error.contains("failed"));
        assertThrows(IllegalStateException.class, project::trainedModel);
        new TrainNetworkInteractor(project, (a, b, c) -> result()).execute(new TrainNetwork.Input(2, 0.03), output);
        assertNotNull(project.trainedModel());
    }

    @Test void duplicateTrainingAndEditsAreRejectedWhileEngineIsActive() throws Exception {
        LearningProject project = readyProject();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        TrainingEngine engine = (a, b, c) -> {
            started.countDown();
            try { if (!release.await(3, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out"); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IllegalStateException(exception); }
            return result();
        };
        TrainNetwork interactor = new TrainNetworkInteractor(project, engine);
        Thread thread = new Thread(() -> interactor.execute(new TrainNetwork.Input(2, 0.03), new Capture<>()));
        thread.start();
        try {
            assertTrue(started.await(3, TimeUnit.SECONDS));
            Capture<TrainNetwork.Output> duplicate = new Capture<>();
            interactor.execute(new TrainNetwork.Input(2, 0.03), duplicate);
            assertTrue(duplicate.error.contains("progress"));
            assertThrows(IllegalStateException.class, () -> project.selectDataset(dataset(), project.datasetSelection()));
            assertThrows(IllegalStateException.class, project::trainedModel);
        } finally { release.countDown(); thread.join(3000); }
        assertFalse(thread.isAlive());
        assertNotNull(project.trainedModel());
    }
}

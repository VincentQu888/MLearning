package mlearning.use_case;

import static mlearning.use_case.Fixtures.Capture;
import static mlearning.use_case.Fixtures.dataset;
import static mlearning.use_case.Fixtures.readyProject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import mlearning.entities.LearningProject;
import mlearning.use_case.train.TrainNetwork;
import mlearning.use_case.train.TrainNetworkInteractor;
import mlearning.use_case.train.TrainingEngine;

class TrainNetworkInteractorTest {
    private TrainingEngine.Result result() {
        return new TrainingEngine.Result(
                values -> new double[] {0.9, 0.1}, List.of(0.5, 0.2), 0.9, 8, 2);
    }

    @Test
    void passesSettingsAndPresentsHeldOutResults() {
        final LearningProject project = readyProject();
        final TrainingEngine engine =
                (data, definition, settings) -> {
                    assertEquals(2, settings.epochs());
                    assertEquals(0.03, settings.learningRate());
                    return result();
                };
        final Capture<TrainNetwork.Output> output = new Capture<>();
        new TrainNetworkInteractor(project, engine)
                .execute(new TrainNetwork.Input(2, 0.03), output);
        assertEquals(0.9, output.result().accuracy());
        assertEquals(207, output.result().splitSeed());
        assertNotNull(project.trainedModel());
    }

    @Test
    void rejectsInvalidSettingsAndMissingSetup() {
        final Capture<TrainNetwork.Output> output = new Capture<>();
        final TrainNetwork useCase =
                new TrainNetworkInteractor(
                        new LearningProject(), (data, definition, settings) -> fail("Do not train"));
        useCase.execute(new TrainNetwork.Input(0, 0.03), output);
        assertTrue(output.error().contains("Epochs"));
        useCase.execute(new TrainNetwork.Input(2, 0.03), output);
        assertTrue(output.error().contains("dataset"));
    }

    @Test
    void failedRunCannotExposePartiallyTrainedModelAndCanBeRetried() {
        final LearningProject project = readyProject();
        project.finishTraining(values -> new double[] {0.9, 0.1});
        final Capture<TrainNetwork.Output> output = new Capture<>();
        new TrainNetworkInteractor(
                        project,
                        (data, definition, settings) -> {
                            throw new IllegalStateException("Example engine failure");
                        })
                .execute(new TrainNetwork.Input(2, 0.03), output);
        assertTrue(output.error().contains("failed"));
        assertThrows(IllegalStateException.class, project::trainedModel);
        new TrainNetworkInteractor(project, (data, definition, settings) -> result())
                .execute(new TrainNetwork.Input(2, 0.03), output);
        assertNotNull(project.trainedModel());
    }

    @Test
    void duplicateTrainingAndEditsAreRejectedWhileEngineIsActive() throws Exception {
        final LearningProject project = readyProject();
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final TrainingEngine engine =
                (data, definition, settings) -> {
                    started.countDown();
                    awaitRelease(release);
                    return result();
                };
        final TrainNetwork interactor = new TrainNetworkInteractor(project, engine);
        final Thread thread =
                new Thread(
                        () -> interactor.execute(new TrainNetwork.Input(2, 0.03), new Capture<>()));
        thread.start();
        try {
            assertTrue(started.await(3, TimeUnit.SECONDS));
            final Capture<TrainNetwork.Output> duplicate = new Capture<>();
            interactor.execute(new TrainNetwork.Input(2, 0.03), duplicate);
            assertTrue(duplicate.error().contains("progress"));
            assertThrows(
                    IllegalStateException.class,
                    () -> project.selectDataset(dataset(), project.datasetSelection()));
            assertThrows(IllegalStateException.class, project::trainedModel);
        }
        finally {
            release.countDown();
            thread.join(3000);
        }
        assertFalse(thread.isAlive());
        assertNotNull(project.trainedModel());
    }

    @Test
    void unexpectedEngineErrorStillUnlocksWorkspace() {
        final LearningProject project = readyProject();
        final TrainNetwork failing = new TrainNetworkInteractor(project, (data, definition, settings) -> {
            throw new UnsupportedOperationException("Unexpected engine error");
        });
        final TrainNetwork.Input input = new TrainNetwork.Input(2, 0.03);
        assertThrows(UnsupportedOperationException.class, () -> failing.execute(input, new Capture<>()));
        project.requireIdle();
        assertThrows(IllegalStateException.class, project::trainedModel);
    }

    private static void awaitRelease(CountDownLatch release) {
        try {
            if (!release.await(3, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out");
            }
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }
}

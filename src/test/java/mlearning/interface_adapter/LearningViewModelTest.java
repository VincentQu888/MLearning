package mlearning.interface_adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import mlearning.use_case.build.BuildNetwork;
import mlearning.use_case.predict.PredictClass;
import mlearning.use_case.prepare.PrepareDataset;
import mlearning.use_case.train.TrainNetwork;

class LearningViewModelTest {
    public static PrepareDataset.Output dataset() {
        return new PrepareDataset.Output(
                "Iris",
                "test",
                List.of("length", "width"),
                List.of("a", "b"),
                10,
                List.of(new PrepareDataset.Row(List.of(1.0, 2.0), "a")));
    }

    @Test
    void preparedDatasetCreatesMatchingDraftAndNotifiesObservers() {
        final LearningViewModel model = new LearningViewModel();
        final AtomicInteger changes = new AtomicInteger();
        model.addListener(event -> changes.incrementAndGet());
        model.datasetPrepared(dataset());
        assertEquals(3, model.layers().size());
        assertEquals(2, model.layers().get(0).neurons());
        assertEquals(2, model.layers().get(2).neurons());
        assertFalse(model.canTrain());
        assertFalse(model.canPredict());
        assertTrue(changes.get() > 0);
        assertThrows(UnsupportedOperationException.class, () -> model.layers().clear());
    }

    @Test
    void draftAndDatasetChangesInvalidateDisplayedTraining() {
        final LearningViewModel model = new LearningViewModel();
        model.datasetPrepared(dataset());
        model.networkApplied(new BuildNetwork.Output(3, 22));
        assertTrue(model.canTrain());
        new TrainingPresenter(model, Runnable::run)
                .present(new TrainNetwork.Output(List.of(0.5, 0.1), 0.9, 8, 2, 207));
        model.predictionCompleted(
                new PredictClass.Output("a", List.of("a", "b"), List.of(0.9, 0.1)));
        assertTrue(model.canPredict());
        model.replaceLayers(model.layers());
        assertFalse(model.canTrain());
        assertFalse(model.canPredict());
        assertNull(model.training());
        assertNull(model.prediction());
        model.datasetSelectionChanged();
        assertFalse(model.canEditNetwork());
    }

    @Test
    void failedOperationAndBusyStateAreVisibleAndRecoverable() {
        final LearningViewModel model = new LearningViewModel();
        model.datasetPrepared(dataset());
        model.beginTask("Working");
        assertTrue(model.busy());
        assertFalse(model.canEditNetwork());
        model.fail("Try again");
        model.endTask();
        assertFalse(model.busy());
        assertEquals("Try again", model.error());
        model.beginTask("Retry");
        assertEquals("", model.error());
        model.endTask();
    }
}

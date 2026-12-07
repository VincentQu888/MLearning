package mlearning.usecase;

import mlearning.entity.Dataset;
import mlearning.entity.LearningProject;
import mlearning.entity.ModelDefinition;
import mlearning.entity.TrainingSettings;
import mlearning.usecase.experiment.ExperimentFiles;
import mlearning.usecase.experiment.ExperimentInteractor;
import mlearning.usecase.experiment.ExperimentStore;
import mlearning.usecase.train.TrainNetwork;
import org.junit.jupiter.api.Test;
import java.util.List;
import static mlearning.usecase.Fixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class ExperimentInteractorTest {
    private final LearningProject active = readyProject();
    private final MemoryStore store = new MemoryStore();
    private final ExperimentInteractor files = new ExperimentInteractor(active, source -> {
        if (!source.equals("fake")) throw new DatasetGateway.AccessException("Dataset unavailable.", null);
        return dataset();
    }, store);

    @Test void savesAppliedConfigurationAndReopensItWithoutWeights() {
        active.finishTraining(input -> new double[]{0.6, 0.4});
        var trained = active.trainedModel();
        Capture<String> saved = new Capture<>();
        files.save(new ExperimentFiles.SaveInput("workspace", new TrainNetwork.Input(15, 0.02)), saved);
        assertNull(saved.error);
        assertSame(trained, active.trainedModel());
        assertEquals(active.datasetSelection(), store.config.dataset());
        assertEquals(active.definition().layers(), store.config.layers());
        assertEquals(new TrainingSettings(15, 0.02), store.config.settings());

        LearningProject fresh = new LearningProject();
        Capture<ExperimentFiles.Reopened> reopened = new Capture<>();
        new ExperimentInteractor(fresh, source -> dataset(), store).reopen("workspace", reopened);
        assertNull(reopened.error);
        assertEquals(List.of("x", "y"), reopened.result.dataset().features());
        assertEquals(active.definition(), fresh.definition());
        assertEquals(new TrainNetwork.Input(15, 0.02), reopened.result.settings());
        assertThrows(IllegalStateException.class, fresh::trainedModel);

        files.reopen("workspace", new Capture<>());
        assertThrows(IllegalStateException.class, active::trainedModel);
    }

    @Test void unavailableDatasetOrIncompatibleNetworkLeavesActiveProjectIntact() {
        active.finishTraining(input -> new double[]{0.6, 0.4});
        var trained = active.trainedModel();
        Dataset previous = active.dataset();
        ModelDefinition definition = active.definition();
        assertReopenFails(new Dataset.Selection("unavailable", List.of(0, 1)), "Dataset unavailable");
        assertReopenFails(new Dataset.Selection("fake", List.of(0)), "dataset's input size");
        assertReopenFails(new Dataset.Selection("fake", List.of(2)), "Unknown input feature");
        assertSame(previous, active.dataset());
        assertSame(definition, active.definition());
        assertSame(trained, active.trainedModel());
        assertEquals(new Dataset.Selection("fake", List.of(0, 1)), active.datasetSelection());
    }

    @Test void savingWithoutAnAppliedNetworkFailsBeforeWriting() {
        active.clearDefinition();
        Capture<String> saved = new Capture<>();
        files.save(new ExperimentFiles.SaveInput("workspace", new TrainNetwork.Input(15, 0.02)), saved);
        assertTrue(saved.error.contains("Apply a valid network"));
        assertNull(store.config);
    }

    private void assertReopenFails(Dataset.Selection selection, String error) {
        store.config = new ExperimentStore.Configuration(selection, active.definition().layers(), new TrainingSettings(15, 0.02));
        Capture<ExperimentFiles.Reopened> reopened = new Capture<>();
        files.reopen("workspace", reopened);
        assertNull(reopened.result);
        assertTrue(reopened.error.contains(error), reopened.error);
    }

    private static final class MemoryStore implements ExperimentStore {
        private Configuration config;
        @Override public void save(String file, Configuration value) { config = value; }
        @Override public Configuration load(String file) { return config; }
    }
}

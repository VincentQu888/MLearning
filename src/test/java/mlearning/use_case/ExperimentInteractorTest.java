package mlearning.use_case;

import static mlearning.use_case.Fixtures.Capture;
import static mlearning.use_case.Fixtures.dataset;
import static mlearning.use_case.Fixtures.readyProject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import mlearning.entities.Dataset;
import mlearning.entities.LearningProject;
import mlearning.entities.ModelDefinition;
import mlearning.entities.TrainingSettings;
import mlearning.use_case.experiment.ExperimentFiles;
import mlearning.use_case.experiment.ExperimentInteractor;
import mlearning.use_case.experiment.ExperimentStore;
import mlearning.use_case.train.TrainNetwork;

class ExperimentInteractorTest {
    private final LearningProject active = readyProject();
    private final MemoryStore store = new MemoryStore();
    private final ExperimentInteractor files =
            new ExperimentInteractor(
                    active,
                    source -> {
                        if (!source.equals("fake")) {
                            throw new DatasetGateway.AccessException("Dataset unavailable.", null);
                        }
                        return dataset();
                    },
                    store);

    @Test
    void savesAppliedConfigurationAndReopensItWithoutWeights() {
        active.finishTraining(input -> new double[] {0.6, 0.4});
        final var trained = active.trainedModel();
        final Capture<String> saved = new Capture<>();
        files.save(
                new ExperimentFiles.SaveInput("workspace", new TrainNetwork.Input(15, 0.02)),
                saved);
        assertNull(saved.error());
        assertSame(trained, active.trainedModel());
        assertEquals(active.datasetSelection(), store.config.dataset());
        assertEquals(active.definition().layers(), store.config.layers());
        assertEquals(new TrainingSettings(15, 0.02), store.config.settings());

        final LearningProject fresh = new LearningProject();
        final Capture<ExperimentFiles.Reopened> reopened = new Capture<>();
        new ExperimentInteractor(fresh, source -> dataset(), store).reopen("workspace", reopened);
        assertNull(reopened.error());
        final var restoredDataset = reopened.result().dataset();
        assertEquals(List.of("x", "y"), restoredDataset.features());
        assertEquals(restoredDataset.classes(),
                restoredDataset.sample().stream().map(row -> row.label()).toList());
        assertEquals(active.definition(), fresh.definition());
        assertEquals(new TrainNetwork.Input(15, 0.02), reopened.result().settings());
        assertThrows(IllegalStateException.class, fresh::trainedModel);

        files.reopen("workspace", new Capture<>());
        assertThrows(IllegalStateException.class, active::trainedModel);
    }

    @Test
    void unavailableDatasetOrIncompatibleNetworkLeavesActiveProjectIntact() {
        active.finishTraining(input -> new double[] {0.6, 0.4});
        final var trained = active.trainedModel();
        final Dataset previous = active.dataset();
        final ModelDefinition definition = active.definition();
        assertReopenFails(
                new Dataset.Selection("unavailable", List.of(0, 1)), "Dataset unavailable");
        assertReopenFails(new Dataset.Selection("fake", List.of(0)), "dataset's input size");
        assertReopenFails(new Dataset.Selection("fake", List.of(2)), "Unknown input feature");
        assertSame(previous, active.dataset());
        assertSame(definition, active.definition());
        assertSame(trained, active.trainedModel());
        assertEquals(new Dataset.Selection("fake", List.of(0, 1)), active.datasetSelection());
    }

    @Test
    void savingWithoutAnAppliedNetworkFailsBeforeWriting() {
        active.clearDefinition();
        final Capture<String> saved = new Capture<>();
        files.save(
                new ExperimentFiles.SaveInput("workspace", new TrainNetwork.Input(15, 0.02)),
                saved);
        assertTrue(saved.error().contains("Apply a valid network"));
        assertNull(store.config);
    }

    private void assertReopenFails(Dataset.Selection selection, String error) {
        store.config =
                new ExperimentStore.Configuration(
                        selection, active.definition().layers(), new TrainingSettings(15, 0.02));
        final Capture<ExperimentFiles.Reopened> reopened = new Capture<>();
        files.reopen("workspace", reopened);
        assertNull(reopened.result());
        assertTrue(reopened.error().contains(error), reopened.error());
    }

    private static final class MemoryStore implements ExperimentStore {
        private Configuration config;

        @Override
        public void save(String file, Configuration value) {
            config = value;
        }

        @Override
        public Configuration load(String file) {
            return config;
        }
    }
}

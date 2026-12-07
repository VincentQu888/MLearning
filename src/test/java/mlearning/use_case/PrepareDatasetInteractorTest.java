package mlearning.use_case;

import static mlearning.use_case.Fixtures.Capture;
import static mlearning.use_case.Fixtures.dataset;
import static mlearning.use_case.Fixtures.readyProject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;

import org.junit.jupiter.api.Test;

import mlearning.entities.Dataset;
import mlearning.entities.LearningProject;
import mlearning.use_case.prepare.PrepareDataset;
import mlearning.use_case.prepare.PrepareDatasetInteractor;

class PrepareDatasetInteractorTest {
    @Test
    void selectsFeaturesAndPresentsSampleWithoutExposingEntities() {
        final LearningProject project = readyProject();
        project.finishTraining(values -> new double[] {0.5, 0.5});
        final Capture<PrepareDataset.Output> output = new Capture<>();
        new PrepareDatasetInteractor(project, source -> dataset())
                .execute(new PrepareDataset.Input("fake", List.of(1)), output);
        assertNull(output.error());
        assertEquals(List.of("y"), output.result().features());
        assertEquals(2, output.result().sample().size());
        assertEquals(10, output.result().count());
        assertThrows(IllegalStateException.class, project::definition);
        assertThrows(IllegalStateException.class, project::trainedModel);
    }

    @Test
    void failurePreservesThePreviousDataset() {
        final LearningProject project = readyProject();
        final Dataset original = project.dataset();
        final Capture<PrepareDataset.Output> output = new Capture<>();
        new PrepareDatasetInteractor(
                        project,
                        source -> {
                            throw new DatasetGateway.AccessException("Offline", null);
                        })
                .execute(new PrepareDataset.Input("fake", List.of(0)), output);
        assertEquals("Offline", output.error());
        assertSame(original, project.dataset());
        new PrepareDatasetInteractor(project, source -> dataset())
                .execute(new PrepareDataset.Input("fake", List.of()), output);
        assertNotNull(output.error());
        assertSame(original, project.dataset());
    }

    @Test
    void rejectsSelectionDuringTraining() {
        final LearningProject project = readyProject();
        project.beginTraining();
        final Capture<PrepareDataset.Output> output = new Capture<>();
        new PrepareDatasetInteractor(project, source -> fail("Gateway must not be called"))
                .execute(new PrepareDataset.Input("fake", List.of(0)), output);
        assertTrue(output.error().contains("progress"));
    }
}

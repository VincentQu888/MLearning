package mlearning.usecase;

import mlearning.entity.*;
import mlearning.usecase.prepare.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static mlearning.usecase.Fixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class PrepareDatasetInteractorTest {
    @Test void selectsFeaturesAndPresentsSampleWithoutExposingEntities() {
        LearningProject project = readyProject();
        project.finishTraining(values -> new double[]{0.5, 0.5});
        Capture<PrepareDataset.Output> output = new Capture<>();
        new PrepareDatasetInteractor(project, source -> dataset()).execute(new PrepareDataset.Input("fake", List.of(1)), output);
        assertNull(output.error);
        assertEquals(List.of("y"), output.result.features());
        assertEquals(2, output.result.sample().size());
        assertEquals(10, output.result.count());
        assertThrows(IllegalStateException.class, project::definition);
        assertThrows(IllegalStateException.class, project::trainedModel);
    }

    @Test void failurePreservesThePreviousDataset() {
        LearningProject project = readyProject();
        Dataset original = project.dataset();
        Capture<PrepareDataset.Output> output = new Capture<>();
        new PrepareDatasetInteractor(project, source -> { throw new DatasetGateway.AccessException("Offline", null); })
                .execute(new PrepareDataset.Input("fake", List.of(0)), output);
        assertEquals("Offline", output.error);
        assertSame(original, project.dataset());
        new PrepareDatasetInteractor(project, source -> dataset()).execute(new PrepareDataset.Input("fake", List.of()), output);
        assertNotNull(output.error);
        assertSame(original, project.dataset());
    }

    @Test void rejectsSelectionDuringTraining() {
        LearningProject project = readyProject(); project.beginTraining();
        Capture<PrepareDataset.Output> output = new Capture<>();
        new PrepareDatasetInteractor(project, source -> fail("Gateway must not be called"))
                .execute(new PrepareDataset.Input("fake", List.of(0)), output);
        assertTrue(output.error.contains("progress"));
    }
}

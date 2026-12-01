package mlearning.usecase;

import mlearning.entity.*;
import mlearning.usecase.build.*;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.List;
import static mlearning.usecase.Fixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class BuildNetworkInteractorTest {
    private final List<BuildNetwork.LayerData> valid = List.of(
            new BuildNetwork.LayerData("INPUT", 2, "NONE"), new BuildNetwork.LayerData("DENSE", 4, "RELU"),
            new BuildNetwork.LayerData("OUTPUT", 2, "SOFTMAX"));

    @Test void buildsNetworkAndInvalidatesPreviousTraining() {
        LearningProject project = readyProject(); project.finishTraining(values -> new double[]{0.5, 0.5});
        Capture<BuildNetwork.Output> output = new Capture<>();
        new BuildNetworkInteractor(project).execute(new BuildNetwork.Input(valid), output);
        assertEquals(22, output.result.parameters());
        assertEquals(3, output.result.layerCount());
        assertThrows(IllegalStateException.class, project::trainedModel);
    }

    @Test void rejectsMalformedNetworksAndInvalidatesAppliedDesign() {
        List<List<BuildNetwork.LayerData>> invalid = Arrays.asList(null, List.of(),
                Arrays.asList(valid.get(0), null), List.of(new BuildNetwork.LayerData("BAD", 2, "NONE"), valid.get(2)),
                List.of(new BuildNetwork.LayerData(null, 2, "NONE"), valid.get(2)),
                List.of(valid.get(2), valid.get(0)));
        for (List<BuildNetwork.LayerData> layers : invalid) {
            LearningProject project = readyProject();
            Capture<BuildNetwork.Output> output = new Capture<>();
            new BuildNetworkInteractor(project).execute(new BuildNetwork.Input(layers), output);
            assertNotNull(output.error);
            assertThrows(IllegalStateException.class, project::definition);
        }
    }

    @Test void requiresDatasetAndRejectsEditsDuringTraining() {
        Capture<BuildNetwork.Output> output = new Capture<>();
        new BuildNetworkInteractor(new LearningProject()).execute(new BuildNetwork.Input(valid), output);
        assertTrue(output.error.contains("dataset"));
        LearningProject project = readyProject(); project.beginTraining();
        new BuildNetworkInteractor(project).execute(new BuildNetwork.Input(valid), output);
        assertTrue(output.error.contains("progress"));
    }
}

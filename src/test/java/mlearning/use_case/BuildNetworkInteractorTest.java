package mlearning.use_case;

import static mlearning.use_case.Fixtures.Capture;
import static mlearning.use_case.Fixtures.readyProject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import mlearning.entities.LearningProject;
import mlearning.use_case.build.BuildNetwork;
import mlearning.use_case.build.BuildNetworkInteractor;

class BuildNetworkInteractorTest {
    private final List<BuildNetwork.LayerData> valid =
            List.of(
                    new BuildNetwork.LayerData("INPUT", 2, "NONE"),
                    new BuildNetwork.LayerData("DENSE", 4, "RELU"),
                    new BuildNetwork.LayerData("OUTPUT", 2, "SOFTMAX"));

    @Test
    void buildsNetworkAndInvalidatesPreviousTraining() {
        final LearningProject project = readyProject();
        project.finishTraining(values -> new double[] {0.5, 0.5});
        final Capture<BuildNetwork.Output> output = new Capture<>();
        new BuildNetworkInteractor(project).execute(new BuildNetwork.Input(valid), output);
        assertEquals(22, output.result().parameters());
        assertEquals(3, output.result().layerCount());
        assertThrows(IllegalStateException.class, project::trainedModel);
    }

    @Test
    void rejectsMalformedNetworksAndInvalidatesAppliedDesign() {
        final List<List<BuildNetwork.LayerData>> invalid =
                Arrays.asList(
                        null,
                        List.of(),
                        Arrays.asList(valid.get(0), null),
                        List.of(new BuildNetwork.LayerData("BAD", 2, "NONE"), valid.get(2)),
                        List.of(new BuildNetwork.LayerData(null, 2, "NONE"), valid.get(2)),
                        List.of(valid.get(2), valid.get(0)));
        for (List<BuildNetwork.LayerData> layers : invalid) {
            final LearningProject project = readyProject();
            final Capture<BuildNetwork.Output> output = new Capture<>();
            new BuildNetworkInteractor(project).execute(new BuildNetwork.Input(layers), output);
            assertNotNull(output.error());
            assertThrows(IllegalStateException.class, project::definition);
        }
    }

    @Test
    void requiresDatasetAndRejectsEditsDuringTraining() {
        final Capture<BuildNetwork.Output> output = new Capture<>();
        new BuildNetworkInteractor(new LearningProject())
                .execute(new BuildNetwork.Input(valid), output);
        assertTrue(output.error().contains("dataset"));
        final LearningProject project = readyProject();
        project.beginTraining();
        new BuildNetworkInteractor(project).execute(new BuildNetwork.Input(valid), output);
        assertTrue(output.error().contains("progress"));
    }
}

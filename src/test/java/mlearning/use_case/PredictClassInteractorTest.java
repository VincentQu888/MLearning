package mlearning.use_case;

import static mlearning.use_case.Fixtures.Capture;
import static mlearning.use_case.Fixtures.readyProject;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import mlearning.entities.LearningProject;
import mlearning.use_case.predict.PredictClass;
import mlearning.use_case.predict.PredictClassInteractor;

class PredictClassInteractorTest {
    @Test
    void predictsUsingPreparedFeatureOrder() {
        final LearningProject project = readyProject();
        project.finishTraining(
                values -> {
                    assertArrayEquals(new double[] {2, 3}, values);
                    return new double[] {0.1, 0.9};
                });
        final Capture<PredictClass.Output> output = new Capture<>();
        new PredictClassInteractor(project)
                .execute(new PredictClass.Input(List.of(2.0, 3.0)), output);
        assertEquals("b", output.result().label());
        assertEquals(List.of(0.1, 0.9), output.result().probabilities());
    }

    @Test
    void rejectsMissingModelAndInvalidNumbers() {
        final LearningProject project = readyProject();
        final Capture<PredictClass.Output> output = new Capture<>();
        final PredictClass useCase = new PredictClassInteractor(project);
        useCase.execute(new PredictClass.Input(List.of(2.0, 3.0)), output);
        assertTrue(output.error().contains("Train"));
        project.finishTraining(values -> new double[] {0.9, 0.1});
        for (List<Double> values
                : Arrays.asList(
                        null,
                        List.of(1.0),
                        Arrays.asList(null, 3.0),
                        List.of(Double.NaN, 3.0),
                        List.of(Double.POSITIVE_INFINITY, 3.0),
                        List.of(10001.0, 3.0))) {
            final Capture<PredictClass.Output> invalid = new Capture<>();
            useCase.execute(new PredictClass.Input(values), invalid);
            assertNotNull(invalid.error());
        }
    }
}

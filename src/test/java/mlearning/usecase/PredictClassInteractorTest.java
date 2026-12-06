package mlearning.usecase;

import mlearning.entity.*;
import mlearning.usecase.predict.*;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.List;
import static mlearning.usecase.Fixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class PredictClassInteractorTest {
    @Test void predictsUsingPreparedFeatureOrder() {
        LearningProject project = readyProject();
        project.finishTraining(values -> { assertArrayEquals(new double[]{2, 3}, values); return new double[]{0.1, 0.9}; });
        Capture<PredictClass.Output> output = new Capture<>();
        new PredictClassInteractor(project).execute(new PredictClass.Input(List.of(2.0, 3.0)), output);
        assertEquals("b", output.result.label());
        assertEquals(List.of(0.1, 0.9), output.result.probabilities());
    }

    @Test void rejectsMissingModelAndInvalidNumbers() {
        LearningProject project = readyProject();
        Capture<PredictClass.Output> output = new Capture<>();
        PredictClass useCase = new PredictClassInteractor(project);
        useCase.execute(new PredictClass.Input(List.of(2.0, 3.0)), output);
        assertTrue(output.error.contains("Train"));
        project.finishTraining(values -> new double[]{0.9, 0.1});
        for (List<Double> values : Arrays.asList(null, List.of(1.0), Arrays.asList(null, 3.0),
                List.of(Double.NaN, 3.0), List.of(Double.POSITIVE_INFINITY, 3.0), List.of(10001.0, 3.0))) {
            output.error = null;
            useCase.execute(new PredictClass.Input(values), output);
            assertNotNull(output.error);
        }
    }
}

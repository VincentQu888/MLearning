package mlearning.entities;

import static mlearning.use_case.Fixtures.dataset;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class DatasetTest {
    @Test
    void copiesDataAndPreservesFeatureSelectionOrder() {
        final Dataset data = dataset();
        final double[] values = data.input(0);
        values[0] = 900;
        assertEquals(0, data.input(0)[0]);
        final Dataset selected = data.selectFeatures(List.of(1, 0));
        assertEquals(List.of("y", "x"), selected.features());
        assertArrayEquals(new double[] {1, 0}, selected.input(0));
        assertEquals("Practice", data.name());
        assertEquals("fake", data.source());
    }

    @Test
    void rejectsDuplicateUnknownAndMissingFeatures() {
        for (List<Integer> features
                : Arrays.<List<Integer>>asList(
                        null,
                        List.of(),
                        List.of(0, 0),
                        List.of(5),
                        Arrays.asList((Integer) null))) {
            assertThrows(IllegalArgumentException.class, () -> dataset().selectFeatures(features));
        }
    }

    @Test
    void rejectsInvalidDatasetShapesAndNonFiniteValues() {
        final double[][] values = new double[10][2];
        final int[] labels = new int[10];
        assertThrows(
                IllegalArgumentException.class,
                () -> new Dataset("x", "x", List.of(), List.of("a", "b"), values, labels));
        values[0] = new double[] {1};
        assertThrows(
                IllegalArgumentException.class,
                () -> new Dataset("x", "x", List.of("x", "y"), List.of("a", "b"), values, labels));
        values[0] = new double[] {Double.NaN, 2};
        assertThrows(
                IllegalArgumentException.class,
                () -> new Dataset("x", "x", List.of("x", "y"), List.of("a", "b"), values, labels));
    }
}

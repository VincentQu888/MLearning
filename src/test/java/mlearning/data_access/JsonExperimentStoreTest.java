package mlearning.data_access;

import static mlearning.use_case.Fixtures.readyProject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import mlearning.entities.Dataset;
import mlearning.entities.TrainingSettings;
import mlearning.use_case.experiment.ExperimentStore;

class JsonExperimentStoreTest {
    @TempDir
    Path directory;
    private final JsonExperimentStore store = new JsonExperimentStore();

    @Test
    void roundTripsAndReplacesAnExistingConfiguration() throws Exception {
        final Path file = directory.resolve("experiment.json");
        final ExperimentStore.Configuration first = config(20);
        store.save(file.toString(), first);
        assertEquals(first, new JsonExperimentStore().load(file.toString()));
        final ExperimentStore.Configuration replacement = config(30);
        store.save(file.toString(), replacement);
        assertEquals(replacement, store.load(file.toString()));
    }

    @Test
    void rejectsInvalidFilesAndDoesNotLeavePartialSaves() throws Exception {
        final Path file = directory.resolve("experiment.json");
        assertThrows(ExperimentStore.AccessException.class, () -> store.load(file.toString()));
        for (String content : List.of("null", "{}", "not json", " ".repeat(20_000))) {
            Files.writeString(file, content);
            assertThrows(ExperimentStore.AccessException.class, () -> store.load(file.toString()));
        }
        store.save(file.toString(), config(20));
        final String valid = Files.readString(file);
        for (String invalid
                : List.of(
                        valid + "{}",
                        valid.replace("20", "20.5"),
                        valid.replace("0.02", "null"),
                        valid.replace("0.02", "0.2"))) {
            Files.writeString(file, invalid);
            assertThrows(ExperimentStore.AccessException.class, () -> store.load(file.toString()));
        }
        final Path occupied = Files.createDirectory(directory.resolve("occupied"));
        assertThrows(
                ExperimentStore.AccessException.class,
                () -> store.save(occupied.toString(), config(20)));
        assertTrue(Files.isDirectory(occupied));
        try (var entries = Files.list(directory)) {
            assertEquals(2, entries.count());
        }
    }

    private static ExperimentStore.Configuration config(int epochs) {
        return new ExperimentStore.Configuration(
                new Dataset.Selection("bundled", List.of(2, 0)),
                readyProject().definition().layers(),
                new TrainingSettings(epochs, 0.02));
    }
}

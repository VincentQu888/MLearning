package mlearning.data_access;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import mlearning.use_case.experiment.ExperimentStore;

/** Reads bounded JSON configurations and replaces saved files only after writing succeeds. */
public final class JsonExperimentStore implements ExperimentStore {
    private static final int MAX_FILE_BYTES = 16 * 1024;
    private final JsonMapper mapper =
            JsonMapper.builder()
                    .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .enable(
                            DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                            DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES,
                            DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
                            DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS,
                            DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                    .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                    .build();

    @Override
    public void save(String file, Configuration configuration) {
        try {
            final Path destination = Path.of(file).toAbsolutePath();
            if (destination.getParent() == null) {
                throw new IOException("A destination file is required.");
            }
            final byte[] json =
                    mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(configuration);
            final Path pending =
                    Files.createTempFile(destination.getParent(), ".mlearning-", ".tmp");
            try {
                Files.write(pending, json);
                Files.move(
                        pending,
                        destination,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            }
            finally {
                Files.deleteIfExists(pending);
            }
        }
        catch (IOException | IllegalArgumentException | SecurityException exception) {
            throw new AccessException(
                    "Could not save the experiment. Choose a writable file location and retry.",
                    exception);
        }
    }

    @Override
    public Configuration load(String file) {
        try {
            final Path source = Path.of(file);
            if (!Files.isRegularFile(source)) {
                throw new IOException("Not a regular file.");
            }
            try (var input = Files.newInputStream(source)) {
                final byte[] json = input.readNBytes(MAX_FILE_BYTES + 1);
                if (json.length > MAX_FILE_BYTES) {
                    throw new AccessException("Experiment file is too large.", null);
                }
                final Configuration configuration = mapper.readValue(json, Configuration.class);
                if (configuration == null) {
                    throw new AccessException("Not a valid MLearning experiment file.", null);
                }
                return configuration;
            }
        }
        catch (JsonProcessingException exception) {
            throw new AccessException("Not a valid MLearning experiment file.", exception);
        }
        catch (IOException | IllegalArgumentException | SecurityException exception) {
            throw new AccessException(
                    "Could not read the experiment. Check that the file exists and is readable.",
                    exception);
        }
    }
}

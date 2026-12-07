package mlearning.use_case.experiment;

import java.util.List;
import java.util.Objects;

import mlearning.entities.Dataset;
import mlearning.entities.Layer;
import mlearning.entities.TrainingSettings;

/**
 * Outbound port for experiment configurations; neither dataset rows nor training results are
 * stored.
 */
public interface ExperimentStore {
    /**
     * Writes the configuration to the requested destination.
     *
     * @param file destination path
     * @param configuration dataset selection, layers, and training settings
     */
    void save(String file, Configuration configuration);

    /**
     * Reads the configuration at the requested path.
     *
     * @param file saved experiment path
     * @return saved configuration
     */
    Configuration load(String file);

    record Configuration(Dataset.Selection dataset, List<Layer> layers, TrainingSettings settings) {
        public Configuration {
            Objects.requireNonNull(dataset);
            layers = List.copyOf(layers);
            Objects.requireNonNull(settings);
        }
    }

    final class AccessException extends RuntimeException {
        public AccessException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

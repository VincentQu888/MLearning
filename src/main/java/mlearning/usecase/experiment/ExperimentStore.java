package mlearning.usecase.experiment;

import mlearning.entity.Dataset;
import mlearning.entity.Layer;
import mlearning.entity.TrainingSettings;
import java.util.List;
import java.util.Objects;

/** Outbound port for experiment configurations; neither dataset rows nor training results are stored. */
public interface ExperimentStore {
    record Configuration(Dataset.Selection dataset, List<Layer> layers, TrainingSettings settings) {
        public Configuration {
            Objects.requireNonNull(dataset);
            layers = List.copyOf(layers);
            Objects.requireNonNull(settings);
        }
    }

    void save(String file, Configuration configuration);
    Configuration load(String file);

    final class AccessException extends RuntimeException {
        public AccessException(String message, Throwable cause) { super(message, cause); }
    }
}

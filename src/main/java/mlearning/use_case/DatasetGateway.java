package mlearning.use_case;

import mlearning.entities.Dataset;

/**
 * Supplies curated Iris data from the selected source, or throws AccessException. Implementations
 * must never silently substitute a different source.
 */
@FunctionalInterface
public interface DatasetGateway {
    /**
     * Loads the requested curated source without silently substituting another.
     *
     * @param source curated dataset key
     * @return rows and metadata for the selected source
     */
    Dataset load(String source);

    class AccessException extends RuntimeException {
        public AccessException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

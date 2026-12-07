package mlearning.use_case;

/**
 * A per-operation output port. No Swing, HTTP, JSON, or view types cross this boundary.
 *
 * @param <T> type of the use-case result
 */
public interface OutputBoundary<T> {
    /**
     * Delivers a successful use-case result.
     *
     * @param result result to present
     */
    void present(T result);

    /**
     * Delivers a user-facing failure.
     *
     * @param message reason the operation failed
     */
    void fail(String message);
}

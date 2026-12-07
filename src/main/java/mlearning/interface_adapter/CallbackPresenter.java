package mlearning.interface_adapter;

import java.util.concurrent.Executor;
import java.util.function.Consumer;

import mlearning.use_case.OutputBoundary;

/**
 * Presents plain use-case data on an injected UI dispatcher; knows no Swing components.
 *
 * @param <T> type of the use-case result
 */
public final class CallbackPresenter<T> implements OutputBoundary<T> {
    private final Consumer<T> success;
    private final Consumer<String> failure;
    private final Executor dispatcher;

    public CallbackPresenter(Consumer<T> success, Consumer<String> failure, Executor dispatcher) {
        this.success = success;
        this.failure = failure;
        this.dispatcher = dispatcher;
    }

    @Override
    public void present(T result) {
        dispatcher.execute(() -> success.accept(result));
    }

    @Override
    public void fail(String message) {
        dispatcher.execute(() -> failure.accept(message));
    }
}

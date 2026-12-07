package mlearning.interface_adapter;

import java.util.Locale;
import java.util.concurrent.Executor;

import mlearning.use_case.OutputBoundary;
import mlearning.use_case.train.TrainNetwork;

/** Formats training metrics for the view model and publishes them on the UI thread. */
final class TrainingPresenter implements OutputBoundary<TrainNetwork.Output> {
    private static final int PERCENT_SCALE = 100;
    private final LearningViewModel model;
    private final Executor dispatcher;

    TrainingPresenter(LearningViewModel model, Executor dispatcher) {
        this.model = model;
        this.dispatcher = dispatcher;
    }

    @Override
    public void present(TrainNetwork.Output result) {
        final String accuracy = String.format(Locale.ROOT, "%.1f%%", result.accuracy() * PERCENT_SCALE);
        final String loss = String.format(Locale.ROOT, "Final training loss: %.4f",
                result.losses().get(result.losses().size() - 1));
        final String details = result.trainingCount() + " training / " + result.testCount() + " held-out examples.\n"
                + result.losses().size() + " epochs / split seed " + result.splitSeed()
                + ".\nSmall-sample accuracy is not a guarantee.";
        final var display = new LearningViewModel.TrainingResult(
                accuracy + " held-out accuracy", loss, details, result.losses(),
                result.losses().stream().map(value -> String.format(Locale.ROOT, "%.6f", value)).toList());
        final String status = "Training complete. Held-out accuracy: " + accuracy + ". Try a prediction.";
        dispatcher.execute(() -> model.trainingCompleted(display, status));
    }

    @Override
    public void fail(String message) {
        dispatcher.execute(() -> model.fail(message));
    }
}

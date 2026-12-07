package mlearning.views;

import java.util.concurrent.ExecutionException;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import mlearning.interface_adapter.LearningViewModel;

/** One task at a time, off the event-dispatch thread; all completion changes are on the EDT. */
public final class SwingTaskRunner {
    private final LearningViewModel model;

    public SwingTaskRunner(LearningViewModel model) {
        this.model = model;
    }

    /**
     * Runs one operation off the event-dispatch thread.
     *
     * @param message status text while the operation is active
     * @param action operation to run
     * @throws IllegalStateException if called off the event-dispatch thread
     */
    public void run(String message, Runnable action) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException(
                    "Start desktop actions on Swing's event-dispatch thread.");
        }
        if (!model.busy()) {
            startTask(message, action);
        }
    }

    private void startTask(String message, Runnable action) {
        model.beginTask(message);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                action.run();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                }
                catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    model.fail("The operation was interrupted. Please retry.");
                }
                catch (ExecutionException exception) {
                    System.getLogger(getClass().getName())
                            .log(
                                    System.Logger.Level.ERROR,
                                    "Desktop action failed",
                                    exception.getCause());
                    model.fail("The operation failed unexpectedly. Please retry.");
                }
                finally {
                    model.endTask();
                }
            }
        }.execute();
    }
}

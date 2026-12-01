package mlearning.desktop;

import mlearning.adapter.LearningViewModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.util.concurrent.ExecutionException;

/** One task at a time, off the event-dispatch thread; all completion changes are on the EDT. */
public final class SwingTaskRunner {
    private final LearningViewModel model;

    public SwingTaskRunner(LearningViewModel model) { this.model = model; }

    public void run(String message, Runnable action) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("Start desktop actions on Swing's event-dispatch thread.");
        }
        if (model.busy()) { return; }
        model.beginTask(message);
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() { action.run(); return null; }
            @Override protected void done() {
                try { get(); }
                catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    model.fail("The operation was interrupted. Please retry.");
                } catch (ExecutionException exception) {
                    System.getLogger(getClass().getName()).log(System.Logger.Level.ERROR, "Desktop action failed", exception.getCause());
                    model.fail("The operation failed unexpectedly. Please retry.");
                } finally { model.endTask(); }
            }
        }.execute();
    }
}

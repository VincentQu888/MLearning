package mlearning.desktop;

import mlearning.adapter.LearningViewModel;
import org.junit.jupiter.api.Test;
import javax.swing.SwingUtilities;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class SwingTaskRunnerTest {
    @Test void runsOffEdtPublishesOnEdtAndRejectsDuplicateTasks() throws Exception {
        LearningViewModel model = new LearningViewModel();
        SwingTaskRunner tasks = new SwingTaskRunner(model);
        CountDownLatch started = new CountDownLatch(1), release = new CountDownLatch(1), finished = new CountDownLatch(1);
        AtomicBoolean workerOnEdt = new AtomicBoolean(true), observerOffEdt = new AtomicBoolean(), duplicate = new AtomicBoolean();
        model.addListener(event -> { if (!SwingUtilities.isEventDispatchThread()) observerOffEdt.set(true); if (!model.busy()) finished.countDown(); });
        SwingUtilities.invokeAndWait(() -> tasks.run("Working", () -> {
            workerOnEdt.set(SwingUtilities.isEventDispatchThread()); started.countDown();
            try { if (!release.await(3, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out"); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IllegalStateException(exception); }
        }));
        try {
            assertTrue(started.await(3, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> tasks.run("Duplicate", () -> duplicate.set(true)));
            CountDownLatch responsive = new CountDownLatch(1); SwingUtilities.invokeLater(responsive::countDown);
            assertTrue(responsive.await(1, TimeUnit.SECONDS), "EDT must remain responsive during work");
        } finally { release.countDown(); }
        assertTrue(finished.await(3, TimeUnit.SECONDS));
        assertFalse(workerOnEdt.get()); assertFalse(observerOffEdt.get()); assertFalse(duplicate.get());
        assertThrows(IllegalStateException.class, () -> tasks.run("Wrong thread", () -> {}));
    }

    @Test void unexpectedFailureUnlocksControlsAndPresentsAnError() throws Exception {
        LearningViewModel model = new LearningViewModel();
        CountDownLatch finished = new CountDownLatch(1);
        model.addListener(event -> { if (!model.busy()) finished.countDown(); });
        SwingUtilities.invokeAndWait(() -> new SwingTaskRunner(model).run("Fail", () -> { throw new IllegalStateException("Simulated failure"); }));
        assertTrue(finished.await(3, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> { assertFalse(model.busy()); assertTrue(model.error().contains("unexpectedly")); });
    }
}

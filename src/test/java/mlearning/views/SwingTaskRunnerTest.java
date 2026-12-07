package mlearning.views;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import mlearning.interface_adapter.LearningViewModel;

class SwingTaskRunnerTest {
    @Test
    void runsOffEdtPublishesOnEdtAndRejectsDuplicateTasks() throws Exception {
        final LearningViewModel model = new LearningViewModel();
        final SwingTaskRunner tasks = new SwingTaskRunner(model);
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final CountDownLatch finished = new CountDownLatch(1);
        final AtomicBoolean workerOnEdt = new AtomicBoolean(true);
        final AtomicBoolean observerOffEdt = new AtomicBoolean();
        final AtomicBoolean duplicate = new AtomicBoolean();
        model.addListener(event -> {
            if (!SwingUtilities.isEventDispatchThread()) {
                observerOffEdt.set(true);
            }
            if (!model.busy()) {
                finished.countDown();
            }
        });
        final Runnable work = () -> {
            workerOnEdt.set(SwingUtilities.isEventDispatchThread());
            started.countDown();
            waitForRelease(release);
        };
        SwingUtilities.invokeAndWait(() -> tasks.run("Working", work));
        try {
            assertTrue(started.await(3, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> tasks.run("Duplicate", () -> duplicate.set(true)));
            final CountDownLatch responsive = new CountDownLatch(1);
            SwingUtilities.invokeLater(responsive::countDown);
            assertTrue(responsive.await(1, TimeUnit.SECONDS), "EDT must remain responsive during work");
        }
        finally {
            release.countDown();
        }
        assertTrue(finished.await(3, TimeUnit.SECONDS));
        assertFalse(workerOnEdt.get());
        assertFalse(observerOffEdt.get());
        assertFalse(duplicate.get());
        assertThrows(IllegalStateException.class, () -> tasks.run("Wrong thread", () -> { }));
    }

    @Test
    void unexpectedFailureUnlocksControlsAndPresentsAnError() throws Exception {
        final LearningViewModel model = new LearningViewModel();
        final CountDownLatch finished = new CountDownLatch(1);
        model.addListener(event -> {
            if (!model.busy()) {
                finished.countDown();
            }
        });
        final SwingTaskRunner tasks = new SwingTaskRunner(model);
        final Runnable work = () -> {
            throw new IllegalStateException("Simulated failure");
        };
        SwingUtilities.invokeAndWait(() -> tasks.run("Fail", work));
        assertTrue(finished.await(3, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(model.busy());
            assertTrue(model.error().contains("unexpectedly"));
        });
    }

    private static void waitForRelease(CountDownLatch release) {
        try {
            if (!release.await(3, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out");
            }
        }
        catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }
}

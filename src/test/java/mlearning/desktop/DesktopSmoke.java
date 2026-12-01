package mlearning.desktop;

import mlearning.app.Main;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

/** Optional visible-window smoke check, separate from headless Maven tests. Uses only the JDK. */
public final class DesktopSmoke {
    private static LearningPanel panel;
    private static JFrame frame;
    private static Robot robot;

    private DesktopSmoke() { }

    public static void main(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) throw new IllegalStateException("This smoke check needs an interactive desktop.");
        try {
            SwingUtilities.invokeAndWait(() -> {
                SwingAppearance.install();
                panel = Main.createPanel(); frame = new JFrame("MLearning desktop smoke check");
                frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE); frame.setContentPane(panel);
                frame.setSize(1240, 820); frame.setLocationRelativeTo(null);
                frame.setAlwaysOnTop(true); frame.setVisible(true); frame.toFront(); frame.requestFocus(); panel.start();
            });
            robot = new Robot(); robot.setAutoDelay(30);
            await(() -> text("status").contains("150 Iris examples ready") && component("prepare-dataset").isEnabled());
            // Drag an actual palette button into the native JList.
            drag(center("add-dense"), rowPoint(2, true));
            await(() -> layerCount() == 4);
            // Keyboard-only alternative: focus the native button and activate with Space.
            SwingUtilities.invokeAndWait(() -> component("add-dense").requestFocusInWindow());
            await(() -> frame.isFocused());
            robot.keyPress(KeyEvent.VK_SPACE); robot.keyRelease(KeyEvent.VK_SPACE); robot.waitForIdle();
            await(() -> layerCount() == 5);
            click("remove-layer");
            Point hidden = rowPoint(2, false);
            robot.mouseMove(hidden.x, hidden.y); robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); robot.waitForIdle();
            click("remove-layer");
            await(() -> layerCount() == 3);
            // Native row drag deliberately makes an invalid order: input -> output -> hidden.
            drag(rowPoint(2, false), rowPoint(1, true));
            await(() -> ((mlearning.usecase.build.BuildNetwork.LayerData) ((JList<?>) component("network-layers")).getModel().getElementAt(1)).type().equals("OUTPUT"));
            click("apply-network"); await(() -> text("status").contains("Action did not complete"));
            click("move-layer-down"); click("apply-network"); await(() -> text("status").contains("Network applied") && component("train-model").isEnabled());
            click("train-model"); await(() -> text("status").contains("Training complete") && component("train-model").isEnabled());
            require(onEdt(() -> ((JLabel) component("held-out-accuracy")).getText().contains("96.7%")), "Unexpected default held-out accuracy");
            SwingUtilities.invokeAndWait(() -> ((JTabbedPane) component("workflow-tabs")).setSelectedIndex(1));
            click("predict-species"); await(() -> text("prediction-result").contains("Predicted species: setosa") && component("predict-species").isEnabled());
            capture("desktop-prediction.png");
            SwingUtilities.invokeAndWait(() -> ((JTabbedPane) component("workflow-tabs")).setSelectedIndex(0));
            capture("desktop-training.png");
            if (java.util.Arrays.asList(args).contains("--openml")) {
                SwingUtilities.invokeAndWait(() -> ((JComboBox<?>) component("dataset-source")).setSelectedIndex(1));
                click("prepare-dataset");
                await(() -> text("dataset-description").contains("OpenML Iris #61") && component("prepare-dataset").isEnabled(), 60);
                System.out.println("PASS: live OpenML metadata and ARFF retrieval through the Swing dataset action.");
            }
            System.out.println("PASS: Swing palette drag, native row drag, keyboard addition, invalid-order repair, real training, prediction.");
            System.out.println("Screenshots: target/desktop-training.png and target/desktop-prediction.png");
        } finally { if (frame != null) SwingUtilities.invokeAndWait(frame::dispose); }
    }

    private static Component component(String name) {
        Component result = find(panel, name);
        if (result == null) throw new IllegalStateException("No component: " + name);
        return result;
    }
    private static Component find(Component root, String name) {
        if (name.equals(root.getName())) return root;
        if (root instanceof Container container) for (Component child : container.getComponents()) {
            Component found = find(child, name); if (found != null) return found;
        }
        return null;
    }
    private static String text(String name) { return ((JTextArea) component(name)).getText(); }
    private static int layerCount() { return ((JList<?>) component("network-layers")).getModel().getSize(); }
    private static Point center(String name) throws Exception {
        return onEdt(() -> { Component c = component(name); Point p = c.getLocationOnScreen(); return new Point(p.x + c.getWidth() / 2, p.y + c.getHeight() / 2); });
    }
    private static Point rowPoint(int index, boolean before) throws Exception {
        return onEdt(() -> {
            JList<?> list = (JList<?>) component("network-layers"); list.ensureIndexIsVisible(index);
            Rectangle row = list.getCellBounds(index, index); Point p = list.getLocationOnScreen();
            return new Point(p.x + row.width / 2, p.y + row.y + (before ? 2 : row.height / 2));
        });
    }
    private static void click(String name) throws Exception {
        await(() -> frame.isFocused() && component(name).isEnabled()); Point p = center(name);
        robot.mouseMove(p.x, p.y); robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); robot.waitForIdle();
    }
    private static void drag(Point from, Point to) throws Exception {
        await(() -> frame.isFocused());
        robot.mouseMove(from.x, from.y); robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        for (int i = 1; i <= 20; i++) robot.mouseMove(from.x + (to.x - from.x) * i / 20, from.y + (to.y - from.y) * i / 20);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); robot.waitForIdle();
    }
    private static void await(Callable<Boolean> condition) throws Exception { await(condition, 12); }
    private static void await(Callable<Boolean> condition, int seconds) throws Exception {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(seconds);
        while (System.nanoTime() < deadline) { if (onEdt(condition)) return; Thread.sleep(25); }
        throw new AssertionError("Desktop condition timed out. Status: " + onEdt(() -> text("status")));
    }
    private static <T> T onEdt(Callable<T> action) throws Exception {
        AtomicReference<T> result = new AtomicReference<>(); AtomicReference<Exception> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> { try { result.set(action.call()); } catch (Exception exception) { error.set(exception); } });
        if (error.get() != null) throw error.get(); return result.get();
    }
    private static void capture(String name) throws Exception {
        robot.waitForIdle();
        // Paint only this app's content: never capture other applications on a shared desktop.
        var image = onEdt(() -> {
            var buffer = new java.awt.image.BufferedImage(panel.getWidth(), panel.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = buffer.createGraphics();
            try { panel.printAll(graphics); } finally { graphics.dispose(); }
            return buffer;
        });
        ImageIO.write(image, "png", Path.of("target", name).toFile());
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}

package mlearning.views;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import mlearning.app.Main;
import mlearning.use_case.build.BuildNetwork.LayerData;

/** Optional visible-window smoke check, separate from headless Maven tests. Uses only the JDK. */
public final class MainDesktopSmoke {
    private static LearningPanel panel;
    private static JFrame frame;
    private static Robot robot;

    private MainDesktopSmoke() {
    }

    /**
     * Runs the native desktop smoke flow and saves screenshots of the app.
     *
     * @param args pass {@code --openml} to also check live dataset retrieval
     * @throws Exception if the desktop flow cannot complete
     * @throws IllegalStateException if no interactive desktop is available
     */
    public static void main(String[] args) throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("This smoke check needs an interactive desktop.");
        }
        try {
            SwingUtilities.invokeAndWait(MainDesktopSmoke::openWindow);
            robot = new Robot();
            robot.setAutoDelay(30);
            awaitStatus("150 Iris examples ready", "prepare-dataset");
            exerciseBlockEditor();
            trainAndPredict();
            if (List.of(args).contains("--openml")) {
                checkOpenMl();
            }
            System.out.println("PASS: Swing palette drag, native row drag, keyboard addition, invalid-order"
                    + " repair, real training, prediction.");
            System.out.println("Screenshots: target/desktop-training.png and target/desktop-prediction.png");
        }
        finally {
            if (frame != null) {
                SwingUtilities.invokeAndWait(frame::dispose);
            }
        }
    }

    private static void openWindow() {
        SwingAppearance.install();
        panel = Main.createPanel();
        frame = new JFrame("MLearning desktop smoke check");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setContentPane(panel);
        frame.setSize(1240, 820);
        frame.setLocationRelativeTo(null);
        frame.setAlwaysOnTop(true);
        frame.setVisible(true);
        frame.toFront();
        frame.requestFocus();
        panel.start();
    }

    private static void exerciseBlockEditor() throws Exception {
        drag(center("add-dense"), rowPoint(2, true));
        await(() -> layerCount() == 4);
        // Keyboard-only alternative to adding a layer by drag and drop.
        SwingUtilities.invokeAndWait(() -> component("add-dense").requestFocusInWindow());
        await(() -> frame.isFocused());
        robot.keyPress(KeyEvent.VK_SPACE);
        robot.keyRelease(KeyEvent.VK_SPACE);
        robot.waitForIdle();
        await(() -> layerCount() == 5);
        click("remove-layer");
        click(rowPoint(2, false));
        click("remove-layer");
        await(() -> layerCount() == 3);
        // Start with an invalid order to check validation and the repair action.
        drag(rowPoint(2, false), rowPoint(1, true));
        await(() -> outputAt(1));
        click("apply-network");
        await(() -> text("status").contains("Action did not complete"));
        click("move-layer-down");
        click("apply-network");
        awaitStatus("Network applied", "train-model");
    }

    private static void trainAndPredict() throws Exception {
        click("train-model");
        awaitStatus("Training complete", "train-model");
        require(onEdt(MainDesktopSmoke::showsExpectedAccuracy), "Unexpected default held-out accuracy");
        SwingUtilities.invokeAndWait(() -> selectWorkflowTab(1));
        click("predict-species");
        await(() -> hasTextAndEnabled("prediction-result", "Predicted species: setosa", "predict-species"));
        capture("desktop-prediction.png");
        SwingUtilities.invokeAndWait(() -> selectWorkflowTab(0));
        capture("desktop-training.png");
    }

    private static void checkOpenMl() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ((JComboBox<?>) component("dataset-source")).setSelectedIndex(1);
        });
        click("prepare-dataset");
        await(() -> hasTextAndEnabled("dataset-description", "OpenML Iris #61", "prepare-dataset"), 60);
        System.out.println("PASS: live OpenML metadata and ARFF retrieval through the Swing dataset action.");
    }

    private static void selectWorkflowTab(int index) {
        ((JTabbedPane) component("workflow-tabs")).setSelectedIndex(index);
    }

    private static boolean showsExpectedAccuracy() {
        return ((JLabel) component("held-out-accuracy")).getText().contains("96.7%");
    }

    private static void awaitStatus(String message, String button) throws Exception {
        await(() -> hasTextAndEnabled("status", message, button));
    }

    private static boolean hasTextAndEnabled(String textName, String message, String button) {
        return text(textName).contains(message) && component(button).isEnabled();
    }

    private static Component component(String name) {
        final Component result = find(panel, name);
        if (result == null) {
            throw new IllegalStateException("No component: " + name);
        }
        return result;
    }

    private static Component find(Component root, String name) {
        Component found = null;
        if (name.equals(root.getName())) {
            found = root;
        }
        else if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                found = find(child, name);
                if (found != null) {
                    break;
                }
            }
        }
        return found;
    }

    private static String text(String name) {
        return ((JTextArea) component(name)).getText();
    }

    private static int layerCount() {
        return networkLayers().getModel().getSize();
    }

    private static boolean outputAt(int row) {
        final LayerData layer = (LayerData) networkLayers().getModel().getElementAt(row);
        return "OUTPUT".equals(layer.type());
    }

    private static JList<?> networkLayers() {
        return (JList<?>) component("network-layers");
    }

    private static Point center(String name) throws Exception {
        return onEdt(() -> {
            final Component target = component(name);
            final Point origin = target.getLocationOnScreen();
            return new Point(origin.x + target.getWidth() / 2, origin.y + target.getHeight() / 2);
        });
    }

    private static Point rowPoint(int index, boolean before) throws Exception {
        return onEdt(() -> pointInRow(index, before));
    }

    private static Point pointInRow(int index, boolean before) {
        final JList<?> list = networkLayers();
        list.ensureIndexIsVisible(index);
        final Rectangle row = list.getCellBounds(index, index);
        final Point origin = list.getLocationOnScreen();
        int offset = row.height / 2;
        if (before) {
            offset = 2;
        }
        return new Point(origin.x + row.width / 2, origin.y + row.y + offset);
    }

    private static void click(String name) throws Exception {
        await(() -> frame.isFocused() && component(name).isEnabled());
        click(center(name));
    }

    private static void click(Point location) {
        robot.mouseMove(location.x, location.y);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        robot.waitForIdle();
    }

    private static void drag(Point from, Point destination) throws Exception {
        await(() -> frame.isFocused());
        robot.mouseMove(from.x, from.y);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        for (int step = 1; step <= 20; step++) {
            robot.mouseMove(from.x + (destination.x - from.x) * step / 20,
                    from.y + (destination.y - from.y) * step / 20);
        }
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
        robot.waitForIdle();
    }

    private static void await(Callable<Boolean> condition) throws Exception {
        await(condition, 12);
    }

    private static void await(Callable<Boolean> condition, int seconds) throws Exception {
        final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        boolean satisfied = false;
        while (!satisfied && System.nanoTime() < deadline) {
            satisfied = onEdt(condition);
            if (!satisfied) {
                Thread.sleep(25);
            }
        }
        if (!satisfied) {
            throw new AssertionError("Desktop condition timed out. Status: " + onEdt(() -> text("status")));
        }
    }

    private static <T> T onEdt(Callable<T> action) throws Exception {
        final FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static void capture(String name) throws Exception {
        robot.waitForIdle();
        final BufferedImage image = onEdt(MainDesktopSmoke::renderPanel);
        ImageIO.write(image, "png", Path.of("target", name).toFile());
    }

    private static BufferedImage renderPanel() {
        // Paint only the app's content, never other windows on the desktop.
        final BufferedImage image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            panel.printAll(graphics);
        }
        finally {
            graphics.dispose();
        }
        return image;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}

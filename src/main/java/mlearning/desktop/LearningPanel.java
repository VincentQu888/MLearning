package mlearning.desktop;

import mlearning.adapter.LearningController;
import mlearning.adapter.LearningViewModel;
import javax.swing.*;
import java.awt.*;

/** Swing-only application view; domain objects and external services never enter this class. */
public final class LearningPanel extends JPanel {
    private final DatasetPanel dataset;

    public LearningPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(14, 14));
        setName("mlearning-workspace"); setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        JPanel header = new JPanel(new BorderLayout(10, 8));
        JLabel title = new JLabel("MLearning / model playground"); title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        title.setForeground(new Color(24, 101, 77)); header.add(title, BorderLayout.NORTH);
        header.add(new JLabel("Prepare data, connect layers, train a real neural network, and try a prediction."), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        dataset = new DatasetPanel(model, controller, tasks);
        NetworkPanel network = new NetworkPanel(model, controller, tasks);
        JTabbedPane workflow = new JTabbedPane(); workflow.setName("workflow-tabs");
        workflow.addTab("03 / Train", new TrainingPanel(model, controller, tasks));
        workflow.addTab("04 / Predict", new PredictionPanel(model, controller, tasks));
        dataset.setMinimumSize(new Dimension(230, 300)); dataset.setPreferredSize(new Dimension(245, 600));
        network.setMinimumSize(new Dimension(400, 300)); network.setPreferredSize(new Dimension(450, 600));
        workflow.setMinimumSize(new Dimension(320, 300)); workflow.setPreferredSize(new Dimension(360, 600));
        JSplitPane centerRight = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, network, workflow);
        centerRight.setResizeWeight(0.55); centerRight.setBorder(null);
        JSplitPane columns = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, dataset, centerRight);
        columns.setResizeWeight(0.22); columns.setBorder(null); add(columns, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(10, 4));
        JTextArea status = new JTextArea(2, 55); status.setName("status"); status.setEditable(false);
        status.setLineWrap(true); status.setWrapStyleWord(true); status.setOpaque(false);
        status.getAccessibleContext().setAccessibleName("Application status");
        JProgressBar progress = new JProgressBar(); progress.setName("task-progress");
        progress.setPreferredSize(new Dimension(120, 18)); progress.getAccessibleContext().setAccessibleName("Operation in progress");
        footer.add(status, BorderLayout.CENTER); footer.add(progress, BorderLayout.EAST);
        JLabel note = new JLabel("Local Swing desktop app / Work is held in memory; closing the window discards it.");
        footer.add(note, BorderLayout.SOUTH); add(footer, BorderLayout.SOUTH);
        Runnable refresh = () -> {
            status.setText(model.status());
            status.setForeground(model.error().isEmpty() ? new Color(28, 86, 65) : new Color(151, 37, 23));
            status.getAccessibleContext().setAccessibleDescription(model.status());
            progress.setVisible(model.busy()); progress.setIndeterminate(model.busy());
        };
        model.addListener(event -> refresh.run()); refresh.run();
    }

    /** Called after the frame is displayed; the initial bundled load is asynchronous too. */
    public void start() { dataset.prepare(); }
}

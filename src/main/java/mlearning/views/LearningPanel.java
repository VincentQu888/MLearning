package mlearning.views;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.function.BiFunction;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;

import mlearning.interface_adapter.LearningController;
import mlearning.interface_adapter.LearningViewModel;

/** Swing-only application view; domain objects and external services never enter this class. */
public final class LearningPanel extends JPanel {
    private static final int WORKSPACE_GAP = 14;
    private static final int OUTER_PADDING = 18;
    private static final float TITLE_FONT_SIZE = 24f;
    private static final Color TITLE_COLOR = new Color(24, 101, 77);
    private static final Color STATUS_COLOR = new Color(28, 86, 65);
    private static final Color ERROR_COLOR = new Color(151, 37, 23);
    private static final Dimension DATASET_MINIMUM = new Dimension(230, 300);
    private static final Dimension DATASET_PREFERRED = new Dimension(245, 600);
    private static final Dimension NETWORK_MINIMUM = new Dimension(400, 300);
    private static final Dimension NETWORK_PREFERRED = new Dimension(450, 600);
    private static final Dimension WORKFLOW_MINIMUM = new Dimension(320, 300);
    private static final Dimension WORKFLOW_PREFERRED = new Dimension(360, 600);
    private static final Dimension PROGRESS_SIZE = new Dimension(120, 18);
    private static final double DATASET_RESIZE_WEIGHT = 0.22;
    private static final double NETWORK_RESIZE_WEIGHT = 0.55;

    private final DatasetPanel dataset;

    public LearningPanel(
            LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        this(model, controller, tasks, ExperimentActions::chooseFile);
    }

    LearningPanel(
            LearningViewModel model,
            LearningController controller,
            SwingTaskRunner tasks,
            BiFunction<Component, Boolean, String> chooseFile) {
        super(new BorderLayout(WORKSPACE_GAP, WORKSPACE_GAP));
        setName("mlearning-workspace");
        setBorder(
                BorderFactory.createEmptyBorder(
                        OUTER_PADDING, OUTER_PADDING, OUTER_PADDING, OUTER_PADDING));
        dataset = new DatasetPanel(model, controller, tasks);
        final NetworkPanel network = new NetworkPanel(model, controller, tasks);
        final TrainingPanel training = new TrainingPanel(model, controller, tasks);
        add(
                createHeader(
                        new ExperimentActions(
                                this, model, controller, tasks, training, chooseFile)),
                BorderLayout.NORTH);
        final JTabbedPane workflow = new JTabbedPane();
        workflow.setName("workflow-tabs");
        workflow.addTab("03 / Train", training);
        workflow.addTab("04 / Predict", new PredictionPanel(model, controller, tasks));
        add(createColumns(network, workflow), BorderLayout.CENTER);
        add(createFooter(model), BorderLayout.SOUTH);
    }

    private static JPanel createHeader(JPanel actions) {
        final JPanel header = new JPanel(new BorderLayout(10, 8));
        final JLabel title = new JLabel("MLearning / model playground");
        title.setFont(title.getFont().deriveFont(Font.BOLD, TITLE_FONT_SIZE));
        title.setForeground(TITLE_COLOR);
        header.add(title, BorderLayout.NORTH);
        header.add(
                new JLabel(
                        "Prepare data, connect layers, train a real neural network, and try a"
                            + " prediction."),
                BorderLayout.CENTER);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JSplitPane createColumns(NetworkPanel network, JTabbedPane workflow) {
        dataset.setMinimumSize(DATASET_MINIMUM);
        dataset.setPreferredSize(DATASET_PREFERRED);
        network.setMinimumSize(NETWORK_MINIMUM);
        network.setPreferredSize(NETWORK_PREFERRED);
        workflow.setMinimumSize(WORKFLOW_MINIMUM);
        workflow.setPreferredSize(WORKFLOW_PREFERRED);
        final JSplitPane centerRight =
                new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, network, workflow);
        centerRight.setResizeWeight(NETWORK_RESIZE_WEIGHT);
        centerRight.setBorder(null);
        final JSplitPane columns =
                new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, dataset, centerRight);
        columns.setResizeWeight(DATASET_RESIZE_WEIGHT);
        columns.setBorder(null);
        return columns;
    }

    private static JPanel createFooter(LearningViewModel model) {
        final JPanel footer = new JPanel(new BorderLayout(10, 4));
        final JTextArea status = new JTextArea(2, 55);
        status.setName("status");
        status.setEditable(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        status.setOpaque(false);
        status.getAccessibleContext().setAccessibleName("Application status");
        final JProgressBar progress = new JProgressBar();
        progress.setName("task-progress");
        progress.setPreferredSize(PROGRESS_SIZE);
        progress.getAccessibleContext().setAccessibleName("Operation in progress");
        footer.add(status, BorderLayout.CENTER);
        footer.add(progress, BorderLayout.EAST);
        footer.add(
                new JLabel(
                        "Experiment files save settings only. Retrain after reopening to unlock"
                            + " prediction."),
                BorderLayout.SOUTH);
        model.addListener(event -> refreshStatus(model, status, progress));
        refreshStatus(model, status, progress);
        return footer;
    }

    private static void refreshStatus(
            LearningViewModel model, JTextArea status, JProgressBar progress) {
        status.setText(model.status());
        if (model.error().isEmpty()) {
            status.setForeground(STATUS_COLOR);
        }
        else {
            status.setForeground(ERROR_COLOR);
        }
        status.getAccessibleContext().setAccessibleDescription(model.status());
        progress.setVisible(model.busy());
        progress.setIndeterminate(model.busy());
    }

    /** Loads the initial bundled dataset after the window is visible. */
    public void start() {
        dataset.prepare();
    }

    /** Desktop save/reopen controls and file selection. */
    private static final class ExperimentActions extends JPanel {
        private final JButton save = new JButton("Save experiment");
        private final JButton reopen = new JButton("Reopen experiment");
        private final Component owner;
        private final LearningController controller;
        private final SwingTaskRunner tasks;
        private final TrainingPanel training;
        private final BiFunction<Component, Boolean, String> chooseFile;

        ExperimentActions(
                Component owner,
                LearningViewModel model,
                LearningController controller,
                SwingTaskRunner tasks,
                TrainingPanel training,
                BiFunction<Component, Boolean, String> chooseFile) {
            super(new FlowLayout(FlowLayout.RIGHT));
            this.owner = owner;
            this.controller = controller;
            this.tasks = tasks;
            this.training = training;
            this.chooseFile = chooseFile;
            save.setName("save-experiment");
            save.setMnemonic(KeyEvent.VK_S);
            save.setToolTipText("Save the prepared dataset, applied network, and training settings.");
            save.addActionListener(event -> saveExperiment());
            reopen.setName("reopen-experiment");
            reopen.setMnemonic(KeyEvent.VK_E);
            reopen.addActionListener(event -> reopenExperiment());
            add(save);
            add(reopen);
            model.addListener(event -> refresh(model));
            refresh(model);
        }

        private void refresh(LearningViewModel model) {
            save.setEnabled(model.canTrain());
            reopen.setEnabled(!model.busy());
        }

        private void saveExperiment() {
            final var settings = training.readSettings();
            if (settings != null) {
                final String file = chooseFile.apply(owner, true);
                if (file != null) {
                    tasks.run("Saving experiment...",
                            () -> controller.saveExperiment(file, settings.epochs(), settings.learningRate()));
                }
            }
        }

        private void reopenExperiment() {
            final String file = chooseFile.apply(owner, false);
            if (file != null) {
                tasks.run("Reopening experiment...", () -> controller.reopenExperiment(file));
            }
        }

        static String chooseFile(Component parent, boolean saving) {
            final JFileChooser chooser = new JFileChooser();
            final int choice;
            if (saving) {
                chooser.setSelectedFile(new File("experiment.json"));
                choice = chooser.showSaveDialog(parent);
            }
            else {
                choice = chooser.showOpenDialog(parent);
            }
            String path = null;
            if (choice == JFileChooser.APPROVE_OPTION) {
                final File selected = chooser.getSelectedFile();
                if (!saving || !selected.exists() || confirmReplacement(parent)) {
                    path = selected.getAbsolutePath();
                }
            }
            return path;
        }

        private static boolean confirmReplacement(Component parent) {
            return JOptionPane.showConfirmDialog(
                            parent,
                            "Replace the existing file?",
                            "Save experiment",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE)
                    == JOptionPane.YES_OPTION;
        }
    }
}

package mlearning.views;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.io.IOException;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.DropMode;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.TransferHandler;
import javax.swing.border.Border;

import mlearning.entities.ModelDefinition;
import mlearning.interface_adapter.LearningController;
import mlearning.interface_adapter.LearningViewModel;
import mlearning.use_case.build.BuildNetwork.LayerData;

/** Swing block editor. */
final class NetworkPanel extends JPanel {
    private static final int HORIZONTAL_GAP = 8;
    private static final int VERTICAL_GAP = 10;
    private static final int CONTROL_GAP = 12;

    private final LearningViewModel model;
    private final NetworkLayerList list;
    private final List<JButton> addButtons = new ArrayList<>();
    private final JButton up = new JButton("Move up");
    private final JButton down = new JButton("Move down");
    private final JButton remove = new JButton("Remove");
    private final JButton apply = new JButton("Apply network");
    private final JSpinner neurons =
            new JSpinner(
                    new SpinnerNumberModel(LearningViewModel.DEFAULT_HIDDEN_NEURONS, 1, 32, 1));
    private final JComboBox<String> activation = new JComboBox<>(new String[] {"TANH", "RELU"});
    private final JTextArea summary = new JTextArea(2, 25);
    private boolean updating;

    NetworkPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(HORIZONTAL_GAP, VERTICAL_GAP));
        this.model = model;
        list = new NetworkLayerList(model, this::addLayer, this::moveLayer);
        setBorder(BorderFactory.createTitledBorder("02 / Network workspace"));
        add(createPalette(), BorderLayout.NORTH);
        list.addListSelectionListener(
                event -> {
                    if (!event.getValueIsAdjusting()) {
                        refreshInspector();
                    }
                });
        add(new JScrollPane(list), BorderLayout.CENTER);
        add(createFooter(controller, tasks), BorderLayout.SOUTH);
        model.addListener(event -> refresh());
        refresh();
    }

    private JPanel createPalette() {
        final JPanel library = new JPanel(new GridLayout(1, 3, 5, 0));
        addPaletteButton(library, "Input", NetworkLayerList.INPUT, KeyEvent.VK_I);
        addPaletteButton(library, "Hidden", NetworkLayerList.DENSE, KeyEvent.VK_H);
        addPaletteButton(library, "Output", NetworkLayerList.OUTPUT, KeyEvent.VK_O);
        final JPanel header = new JPanel(new BorderLayout(0, HORIZONTAL_GAP));
        header.add(library, BorderLayout.NORTH);
        header.add(
                new JLabel("Drag blocks to connect; use buttons to reorder by keyboard."),
                BorderLayout.SOUTH);
        return header;
    }

    private JPanel createFooter(LearningController controller, SwingTaskRunner tasks) {
        final JPanel footer = new JPanel();
        footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
        footer.add(createMoveControls());
        footer.add(createHiddenControls());
        footer.add(Box.createVerticalStrut(CONTROL_GAP));
        summary.setEditable(false);
        summary.setOpaque(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);
        summary.getAccessibleContext().setAccessibleName("Network validation summary");
        footer.add(summary);
        apply.setName("apply-network");
        apply.setMnemonic(KeyEvent.VK_A);
        apply.addActionListener(
                event -> {
                    if (commitNeurons()) {
                        tasks.run("Validating the network...", controller::build);
                    }
                });
        footer.add(apply);
        return footer;
    }

    private JPanel createMoveControls() {
        final JPanel moves = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 4));
        up.setName("move-layer-up");
        down.setName("move-layer-down");
        remove.setName("remove-layer");
        up.setMnemonic(KeyEvent.VK_U);
        down.setMnemonic(KeyEvent.VK_J);
        remove.setMnemonic(KeyEvent.VK_R);
        up.addActionListener(
                event -> moveLayer(list.getSelectedIndex(), list.getSelectedIndex() - 1));
        down.addActionListener(
                event -> moveLayer(list.getSelectedIndex(), list.getSelectedIndex() + 1));
        remove.addActionListener(event -> removeSelectedLayer());
        moves.add(up);
        moves.add(down);
        moves.add(remove);
        return moves;
    }

    private JPanel createHiddenControls() {
        final JPanel properties = new JPanel(new GridLayout(2, 2, 8, 5));
        final JLabel countLabel = new JLabel("Hidden neurons (1-32)");
        countLabel.setLabelFor(neurons);
        final JLabel activationLabel = new JLabel("Activation");
        activationLabel.setLabelFor(activation);
        neurons.setName("hidden-neurons");
        activation.setName("hidden-activation");
        properties.add(countLabel);
        properties.add(activationLabel);
        properties.add(neurons);
        properties.add(activation);
        neurons.addChangeListener(event -> updateHidden());
        activation.addActionListener(event -> updateHidden());
        return properties;
    }

    private void addPaletteButton(JPanel palette, String name, String type, int mnemonic) {
        final JButton button = new JButton("+ " + name);
        button.setName("add-" + type.toLowerCase());
        button.setMnemonic(mnemonic);
        button.setToolTipText("Click to add, or drag into the block list.");
        button.addActionListener(event -> addLayer(type, defaultInsertIndex(type)));
        NetworkLayerList.enablePaletteDrag(button, type);
        addButtons.add(button);
        palette.add(button);
    }

    private int defaultInsertIndex(String type) {
        int index = model.layers().size();
        if (NetworkLayerList.INPUT.equals(type)) {
            index = 0;
        }
        else if (NetworkLayerList.DENSE.equals(type)) {
            for (int position = 0; position < model.layers().size(); position++) {
                if (NetworkLayerList.OUTPUT.equals(model.layers().get(position).type())) {
                    index = position;
                    break;
                }
            }
        }
        return index;
    }

    private void addLayer(String type, int index) {
        if (model.canEditNetwork()) {
            if (model.layers().size() >= ModelDefinition.MAX_LAYERS) {
                model.fail("This playground supports at most " + ModelDefinition.MAX_LAYERS
                        + " blocks. Remove one first.");
            }
            else {
                final List<LayerData> draft = new ArrayList<>(model.layers());
                draft.add(index, defaultLayer(type));
                replaceAndSelect(draft, index);
            }
        }
    }

    private LayerData defaultLayer(String type) {
        return switch (type) {
            case NetworkLayerList.INPUT -> new LayerData(type, model.dataset().features().size(), "NONE");
            case NetworkLayerList.OUTPUT -> new LayerData(type, model.dataset().classes().size(), "SOFTMAX");
            default -> new LayerData(type, LearningViewModel.DEFAULT_HIDDEN_NEURONS, "TANH");
        };
    }

    private void moveLayer(int from, int destination) {
        if (model.canEditNetwork()
                && from >= 0
                && destination >= 0
                && destination < model.layers().size()) {
            final List<LayerData> draft = new ArrayList<>(model.layers());
            draft.add(destination, draft.remove(from));
            replaceAndSelect(draft, destination);
        }
    }

    private void removeSelectedLayer() {
        final int index = list.getSelectedIndex();
        final List<LayerData> draft = new ArrayList<>(model.layers());
        draft.remove(index);
        replaceAndSelect(draft, Math.min(index, draft.size() - 1));
    }

    private void replaceAndSelect(List<LayerData> draft, int index) {
        model.replaceLayers(draft);
        list.setSelectedIndex(index);
        list.requestFocusInWindow();
    }

    private boolean commitNeurons() {
        boolean valid = true;
        if (neurons.isEnabled()) {
            try {
                neurons.commitEdit();
            }
            catch (ParseException exception) {
                model.fail("Hidden neurons must be an integer between 1 and 32.");
                neurons.requestFocusInWindow();
                valid = false;
            }
        }
        return valid;
    }

    private void updateHidden() {
        if (!updating && model.canEditNetwork()) {
            final int index = list.getSelectedIndex();
            if (isHidden(index)) {
                final List<LayerData> draft = new ArrayList<>(model.layers());
                draft.set(
                        index,
                        new LayerData(
                                NetworkLayerList.DENSE,
                                ((Number) neurons.getValue()).intValue(),
                                (String) activation.getSelectedItem()));
                model.replaceLayers(draft);
            }
        }
    }

    private boolean isHidden(int index) {
        return index >= 0 && NetworkLayerList.DENSE.equals(model.layers().get(index).type());
    }

    private void refresh() {
        updating = true;
        list.showLayers(model.layers());
        updating = false;
        list.setEnabled(model.canEditNetwork());
        addButtons.forEach(button -> button.setEnabled(model.canEditNetwork()));
        apply.setEnabled(model.canEditNetwork());
        summary.setText(model.networkSummary());
        refreshInspector();
    }

    private void refreshInspector() {
        if (!updating) {
            final int index = list.getSelectedIndex();
            final boolean editable = model.canEditNetwork() && index >= 0;
            up.setEnabled(editable && index > 0);
            down.setEnabled(editable && index < model.layers().size() - 1);
            remove.setEnabled(editable);
            final boolean hidden = editable && isHidden(index);
            neurons.setEnabled(hidden);
            ((JSpinner.DefaultEditor) neurons.getEditor()).getTextField().setEnabled(hidden);
            activation.setEnabled(hidden);
            if (hidden) {
                updating = true;
                neurons.setValue(model.layers().get(index).neurons());
                activation.setSelectedItem(model.layers().get(index).activation());
                updating = false;
            }
        }
    }

    /** Displays ordered network blocks and delegates palette and row drops to the editor. */
    private static final class NetworkLayerList extends JList<LayerData> {
        static final String INPUT = "INPUT";
        static final String DENSE = "DENSE";
        static final String OUTPUT = "OUTPUT";
        private static final List<String> BLOCK_TYPES = List.of(INPUT, DENSE, OUTPUT);
        private static final int ROW_HEIGHT = 100;
        private static final String ADD = "add";
        private static final String MOVE = "move";
        private static final String SEPARATOR = ":";

        private final DefaultListModel<LayerData> rows = new DefaultListModel<>();
        private final LearningViewModel model;
        private final BiConsumer<String, Integer> addLayer;
        private final BiConsumer<Integer, Integer> moveLayer;

        NetworkLayerList(
                LearningViewModel model,
                BiConsumer<String, Integer> addLayer,
                BiConsumer<Integer, Integer> moveLayer) {
            this.model = model;
            this.addLayer = addLayer;
            this.moveLayer = moveLayer;
            setModel(rows);
            setName("network-layers");
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            setCellRenderer(new LayerRenderer());
            setFixedCellHeight(ROW_HEIGHT);
            getAccessibleContext().setAccessibleName("Network blocks, connected from top to bottom");
            setDropMode(DropMode.INSERT);
            setTransferHandler(new BlockTransferHandler());
            if (!GraphicsEnvironment.isHeadless()) {
                setDragEnabled(true);
            }
        }

        void showLayers(List<LayerData> layers) {
            if (!layers.equals(Collections.list(rows.elements()))) {
                final int selected = getSelectedIndex();
                rows.clear();
                rows.addAll(layers);
                if (layers.isEmpty()) {
                    clearSelection();
                }
                else {
                    setSelectedIndex(Math.min(Math.max(selected, 0), layers.size() - 1));
                }
            }
        }

        static void enablePaletteDrag(JButton button, String type) {
            button.setTransferHandler(
                    new TransferHandler() {
                        @Override
                        public int getSourceActions(JComponent component) {
                            return COPY;
                        }

                        @Override
                        protected Transferable createTransferable(JComponent component) {
                            return new StringSelection(ADD + SEPARATOR + type);
                        }
                    });
            button.addMouseMotionListener(
                    new MouseMotionAdapter() {
                        @Override
                        public void mouseDragged(MouseEvent event) {
                            if (button.isEnabled()) {
                                button.getTransferHandler()
                                        .exportAsDrag(button, event, TransferHandler.COPY);
                            }
                        }
                    });
        }

        private boolean applyDrop(String[] payload, int index) {
            boolean imported = false;
            if (payload.length == 2) {
                if (ADD.equals(payload[0]) && BLOCK_TYPES.contains(payload[1])) {
                    addLayer.accept(payload[1], index);
                    imported = true;
                }
                else if (MOVE.equals(payload[0])) {
                    final int from = Integer.parseInt(payload[1]);
                    if (from >= 0 && from < model.layers().size()) {
                        int destination = index;
                        if (from < index) {
                            destination--;
                        }
                        moveLayer.accept(from, destination);
                        imported = true;
                    }
                }
            }
            return imported;
        }

        private final class BlockTransferHandler extends TransferHandler {
            @Override
            public int getSourceActions(JComponent component) {
                return MOVE;
            }

            @Override
            protected Transferable createTransferable(JComponent component) {
                return new StringSelection(NetworkLayerList.MOVE + SEPARATOR + getSelectedIndex());
            }

            @Override
            public boolean canImport(TransferSupport support) {
                return model.canEditNetwork()
                        && support.isDrop()
                        && support.isDataFlavorSupported(DataFlavor.stringFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                boolean imported = false;
                if (canImport(support)) {
                    try {
                        final String payload =
                                (String)
                                        support.getTransferable()
                                                .getTransferData(DataFlavor.stringFlavor);
                        final int index = ((JList.DropLocation) support.getDropLocation()).getIndex();
                        imported = applyDrop(payload.split(SEPARATOR, 2), index);
                    }
                    catch (UnsupportedFlavorException
                            | IOException
                            | NumberFormatException exception) {
                        imported = false;
                    }
                }
                return imported;
            }
        }

        private static final class LayerRenderer extends JPanel implements ListCellRenderer<LayerData> {
            private static final int TEXT_ROWS = 3;
            private static final int TEXT_GAP = 4;
            private static final float TITLE_SIZE = 16f;
            private static final Color SELECTED_COLOR = new Color(206, 227, 237);
            private static final Color INPUT_COLOR = new Color(224, 240, 231);
            private static final Color DENSE_COLOR = new Color(255, 239, 211);
            private static final Color OUTPUT_COLOR = new Color(231, 237, 251);
            private static final Border CELL_PADDING = BorderFactory.createEmptyBorder(10, 14, 8, 10);
            private static final Border SELECTED_BORDER =
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(32, 99, 120), 2), CELL_PADDING);
            private static final Border DEFAULT_BORDER =
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(new Color(197, 207, 198), 1), CELL_PADDING);

            private final JLabel title = new JLabel();
            private final JLabel settings = new JLabel();
            private final JLabel connection = new JLabel();

            LayerRenderer() {
                super(new GridLayout(TEXT_ROWS, 1, 0, TEXT_GAP));
                add(title);
                add(settings);
                add(connection);
                title.setFont(title.getFont().deriveFont(Font.BOLD, TITLE_SIZE));
            }

            @Override
            public Component getListCellRendererComponent(
                    JList<? extends LayerData> owner,
                    LayerData layer,
                    int index,
                    boolean selected,
                    boolean focus) {
                title.setText((index + 1) + " / " + layerTitle(layer.type()) + " layer");
                settings.setText(layer.neurons() + " neurons / " + layer.activation());
                if (index < owner.getModel().getSize() - 1) {
                    connection.setText("Connected to next layer below");
                }
                else {
                    connection.setText("End of network");
                }
                if (selected) {
                    setBackground(SELECTED_COLOR);
                    setBorder(SELECTED_BORDER);
                }
                else {
                    setBackground(layerColor(layer.type()));
                    setBorder(DEFAULT_BORDER);
                }
                getAccessibleContext()
                        .setAccessibleName(
                                title.getText()
                                        + ", "
                                        + settings.getText()
                                        + ", "
                                        + connection.getText());
                return this;
            }

            private static String layerTitle(String type) {
                return switch (type) {
                    case INPUT -> "Input";
                    case DENSE -> "Hidden";
                    default -> "Output";
                };
            }

            private static Color layerColor(String type) {
                return switch (type) {
                    case INPUT -> INPUT_COLOR;
                    case DENSE -> DENSE_COLOR;
                    default -> OUTPUT_COLOR;
                };
            }
        }
    }
}

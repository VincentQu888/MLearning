package mlearning.desktop;

import mlearning.adapter.LearningController;
import mlearning.adapter.LearningViewModel;
import mlearning.usecase.build.BuildNetwork.LayerData;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Swing block editor. */
final class NetworkPanel extends JPanel {
    private final LearningViewModel model;
    private final DefaultListModel<LayerData> listModel = new DefaultListModel<>();
    private final JList<LayerData> list = new JList<>(listModel);
    private final List<JButton> addButtons = new ArrayList<>();
    private final JButton up = new JButton("Move up");
    private final JButton down = new JButton("Move down");
    private final JButton remove = new JButton("Remove");
    private final JButton apply = new JButton("Apply network");
    private final JSpinner neurons = new JSpinner(new SpinnerNumberModel(8, 1, 32, 1));
    private final JComboBox<String> activation = new JComboBox<>(new String[]{"TANH", "RELU"});
    private final JTextArea summary = new JTextArea(2, 25);
    private boolean updating;

    NetworkPanel(LearningViewModel model, LearningController controller, SwingTaskRunner tasks) {
        super(new BorderLayout(8, 10)); this.model = model;
        setBorder(BorderFactory.createTitledBorder("02 / Network workspace"));
        JPanel library = new JPanel(new GridLayout(1, 3, 5, 0));
        addPalette(library, "Input", "INPUT", KeyEvent.VK_I);
        addPalette(library, "Hidden", "DENSE", KeyEvent.VK_H);
        addPalette(library, "Output", "OUTPUT", KeyEvent.VK_O);
        JPanel header = new JPanel(new BorderLayout(0, 8)); header.add(library, BorderLayout.NORTH);
        header.add(new JLabel("Drag blocks to connect; use buttons to reorder by keyboard."), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        list.setName("network-layers"); list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new LayerRenderer()); list.setFixedCellHeight(100);
        list.getAccessibleContext().setAccessibleName("Network blocks, connected from top to bottom");
        list.setDropMode(DropMode.INSERT); list.setTransferHandler(new BlockTransferHandler());
        if (!GraphicsEnvironment.isHeadless()) list.setDragEnabled(true);
        list.addListSelectionListener(event -> { if (!event.getValueIsAdjusting()) refreshInspector(); });
        add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel footer = new JPanel(); footer.setLayout(new BoxLayout(footer, BoxLayout.Y_AXIS));
        JPanel moves = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 4));
        up.setName("move-layer-up"); down.setName("move-layer-down"); remove.setName("remove-layer");
        up.setMnemonic(KeyEvent.VK_U); down.setMnemonic(KeyEvent.VK_J); remove.setMnemonic(KeyEvent.VK_R);
        up.addActionListener(event -> moveLayer(list.getSelectedIndex(), list.getSelectedIndex() - 1));
        down.addActionListener(event -> moveLayer(list.getSelectedIndex(), list.getSelectedIndex() + 1));
        remove.addActionListener(event -> {
            int index = list.getSelectedIndex();
            List<LayerData> draft = new ArrayList<>(model.layers()); draft.remove(index);
            model.replaceLayers(draft); list.setSelectedIndex(Math.min(index, draft.size() - 1)); list.requestFocusInWindow();
        });
        moves.add(up); moves.add(down); moves.add(remove); footer.add(moves);
        JPanel properties = new JPanel(new GridLayout(2, 2, 8, 5));
        JLabel countLabel = new JLabel("Hidden neurons (1-32)"); countLabel.setLabelFor(neurons);
        JLabel activationLabel = new JLabel("Activation"); activationLabel.setLabelFor(activation);
        neurons.setName("hidden-neurons"); activation.setName("hidden-activation");
        properties.add(countLabel); properties.add(activationLabel); properties.add(neurons); properties.add(activation);
        neurons.addChangeListener(event -> updateHidden()); activation.addActionListener(event -> updateHidden());
        footer.add(properties); footer.add(Box.createVerticalStrut(12));
        summary.setEditable(false); summary.setOpaque(false); summary.setLineWrap(true); summary.setWrapStyleWord(true);
        summary.getAccessibleContext().setAccessibleName("Network validation summary"); footer.add(summary);
        apply.setName("apply-network"); apply.setMnemonic(KeyEvent.VK_A);
        apply.addActionListener(event -> {
            if (!commitNeurons()) return;
            tasks.run("Validating the network...", controller::build);
        });
        footer.add(apply); add(footer, BorderLayout.SOUTH);
        model.addListener(event -> refresh()); refresh();
    }

    private void addPalette(JPanel palette, String name, String type, int mnemonic) {
        JButton button = new JButton("+ " + name); button.setName("add-" + type.toLowerCase()); button.setMnemonic(mnemonic);
        button.setToolTipText("Click to add, or drag into the block list.");
        button.addActionListener(event -> {
            int output = -1;
            for (int i = 0; i < model.layers().size(); i++) if (model.layers().get(i).type().equals("OUTPUT")) { output = i; break; }
            addLayer(type, type.equals("INPUT") ? 0 : type.equals("DENSE") && output >= 0 ? output : model.layers().size());
        });
        button.setTransferHandler(new TransferHandler() {
            @Override public int getSourceActions(JComponent component) { return COPY; }
            @Override protected Transferable createTransferable(JComponent component) { return new StringSelection("add:" + type); }
        });
        button.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseDragged(MouseEvent event) {
                if (button.isEnabled()) button.getTransferHandler().exportAsDrag(button, event, TransferHandler.COPY);
            }
        });
        addButtons.add(button); palette.add(button);
    }

    private void addLayer(String type, int index) {
        if (!model.canEditNetwork()) return;
        if (model.layers().size() >= 5) { model.fail("This playground supports at most five blocks. Remove one first."); return; }
        int size = type.equals("INPUT") ? model.dataset().features().size() : type.equals("OUTPUT") ? model.dataset().classes().size() : 8;
        String function = type.equals("INPUT") ? "NONE" : type.equals("OUTPUT") ? "SOFTMAX" : "TANH";
        List<LayerData> draft = new ArrayList<>(model.layers()); draft.add(index, new LayerData(type, size, function));
        model.replaceLayers(draft); list.setSelectedIndex(index); list.requestFocusInWindow();
    }

    private void moveLayer(int from, int to) {
        if (!model.canEditNetwork() || from < 0 || to < 0 || to >= model.layers().size()) return;
        List<LayerData> draft = new ArrayList<>(model.layers()); draft.add(to, draft.remove(from));
        model.replaceLayers(draft); list.setSelectedIndex(to); list.requestFocusInWindow();
    }

    private boolean commitNeurons() {
        if (!neurons.isEnabled()) return true;
        try { neurons.commitEdit(); return true; }
        catch (java.text.ParseException exception) { model.fail("Hidden neurons must be an integer between 1 and 32."); neurons.requestFocusInWindow(); return false; }
    }

    private void updateHidden() {
        if (updating || !model.canEditNetwork()) return;
        int index = list.getSelectedIndex();
        if (index < 0 || !model.layers().get(index).type().equals("DENSE")) return;
        List<LayerData> draft = new ArrayList<>(model.layers());
        draft.set(index, new LayerData("DENSE", ((Number) neurons.getValue()).intValue(), (String) activation.getSelectedItem()));
        model.replaceLayers(draft);
    }

    private void refresh() {
        List<LayerData> rendered = java.util.Collections.list(listModel.elements());
        if (!rendered.equals(model.layers())) {
            updating = true;
            int selected = list.getSelectedIndex();
            listModel.clear(); listModel.addAll(model.layers());
            list.setSelectedIndex(model.layers().isEmpty() ? -1 : Math.min(Math.max(selected, 0), model.layers().size() - 1));
            updating = false;
        }
        list.setEnabled(model.canEditNetwork());
        addButtons.forEach(button -> button.setEnabled(model.canEditNetwork()));
        apply.setEnabled(model.canEditNetwork()); summary.setText(model.networkSummary()); refreshInspector();
    }

    private void refreshInspector() {
        if (updating) return;
        int index = list.getSelectedIndex();
        boolean editable = model.canEditNetwork() && index >= 0;
        up.setEnabled(editable && index > 0); down.setEnabled(editable && index < model.layers().size() - 1); remove.setEnabled(editable);
        boolean hidden = editable && model.layers().get(index).type().equals("DENSE");
        neurons.setEnabled(hidden); ((JSpinner.DefaultEditor) neurons.getEditor()).getTextField().setEnabled(hidden);
        activation.setEnabled(hidden);
        if (hidden) {
            updating = true; neurons.setValue(model.layers().get(index).neurons()); activation.setSelectedItem(model.layers().get(index).activation()); updating = false;
        }
    }

    private final class BlockTransferHandler extends TransferHandler {
        @Override public int getSourceActions(JComponent component) { return MOVE; }
        @Override protected Transferable createTransferable(JComponent component) { return new StringSelection("move:" + list.getSelectedIndex()); }
        @Override public boolean canImport(TransferSupport support) {
            return model.canEditNetwork() && support.isDrop() && support.isDataFlavorSupported(DataFlavor.stringFlavor);
        }
        @Override public boolean importData(TransferSupport support) {
            if (!canImport(support)) return false;
            try {
                String[] value = ((String) support.getTransferable().getTransferData(DataFlavor.stringFlavor)).split(":", 2);
                int index = ((JList.DropLocation) support.getDropLocation()).getIndex();
                if (value.length != 2) return false;
                if (value[0].equals("add") && List.of("INPUT", "DENSE", "OUTPUT").contains(value[1])) {
                    addLayer(value[1], index); return true;
                }
                if (value[0].equals("move")) {
                    int from = Integer.parseInt(value[1]); if (from < 0 || from >= model.layers().size()) return false;
                    moveLayer(from, from < index ? index - 1 : index); return true;
                }
            } catch (UnsupportedFlavorException | IOException | NumberFormatException exception) { return false; }
            return false;
        }
    }

    private static final class LayerRenderer extends JPanel implements ListCellRenderer<LayerData> {
        private final JLabel title = new JLabel();
        private final JLabel settings = new JLabel();
        private final JLabel connection = new JLabel();
        LayerRenderer() { super(new GridLayout(3, 1, 0, 4)); add(title); add(settings); add(connection); title.setFont(title.getFont().deriveFont(Font.BOLD, 16f)); }
        @Override public Component getListCellRendererComponent(JList<? extends LayerData> owner, LayerData layer, int index, boolean selected, boolean focus) {
            String type = layer.type().equals("DENSE") ? "Hidden" : layer.type().equals("INPUT") ? "Input" : "Output";
            title.setText((index + 1) + " / " + type + " layer"); settings.setText(layer.neurons() + " neurons / " + layer.activation());
            connection.setText(index < owner.getModel().getSize() - 1 ? "Connected to next layer below" : "End of network");
            setBackground(selected ? new Color(206, 227, 237) : layer.type().equals("DENSE") ? new Color(255, 239, 211) : layer.type().equals("INPUT") ? new Color(224, 240, 231) : new Color(231, 237, 251));
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(selected ? new Color(32, 99, 120) : new Color(197, 207, 198), selected ? 2 : 1), BorderFactory.createEmptyBorder(10, 14, 8, 10)));
            getAccessibleContext().setAccessibleName(title.getText() + ", " + settings.getText() + ", " + connection.getText()); return this;
        }
    }
}

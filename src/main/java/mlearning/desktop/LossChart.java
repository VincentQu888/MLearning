package mlearning.desktop;

import javax.swing.JPanel;
import java.awt.*;
import java.util.List;
import java.util.Locale;

/** Native Swing painting; the adjacent JTable exposes the same loss data as text. */
final class LossChart extends JPanel {
    private List<Double> losses = List.of();

    LossChart() {
        setPreferredSize(new Dimension(300, 220)); setBackground(Color.WHITE);
        getAccessibleContext().setAccessibleName("Training loss curve");
    }

    void setLosses(List<Double> values) {
        losses = List.copyOf(values);
        getAccessibleContext().setAccessibleDescription(losses.isEmpty() ? "No training run yet."
                : String.format(Locale.ROOT, "%d epochs; first loss %.4f, final loss %.4f. Exact values are in the epoch table.", losses.size(), losses.get(0), losses.get(losses.size() - 1)));
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (losses.isEmpty()) { g.setColor(Color.DARK_GRAY); g.drawString("Train a model to see its learning curve.", 15, 35); return; }
            int left = 48, right = Math.max(left + 1, getWidth() - 15), top = 20, bottom = Math.max(top + 1, getHeight() - 35);
            double max = Math.max(0.001, losses.stream().mapToDouble(Double::doubleValue).max().orElse(1));
            g.setColor(new Color(220, 227, 222));
            for (int i = 0; i <= 4; i++) { int y = top + (bottom - top) * i / 4; g.drawLine(left, y, right, y); }
            g.setColor(Color.DARK_GRAY); g.drawString(String.format(Locale.ROOT, "%.2f", max), 5, top + 5);
            g.drawString("0", 30, bottom); g.drawString("1", left, bottom + 20);
            g.drawString("Epoch " + losses.size(), Math.max(left + 20, right - 80), bottom + 20);
            g.setColor(new Color(25, 106, 80)); g.setStroke(new BasicStroke(2.2f));
            java.awt.geom.Path2D path = new java.awt.geom.Path2D.Double();
            for (int i = 0; i < losses.size(); i++) {
                double x = left + (right - left) * (double) i / Math.max(1, losses.size() - 1);
                double y = bottom - (bottom - top) * losses.get(i) / max;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            g.draw(path);
            if (losses.size() == 1) g.fillOval(left - 3, (int) (bottom - (bottom - top) * losses.get(0) / max) - 3, 6, 6);
        } finally { g.dispose(); }
    }
}

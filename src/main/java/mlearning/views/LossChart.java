package mlearning.views;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.Locale;

import javax.swing.JPanel;

/** Native Swing painting; the adjacent JTable exposes the same loss data as text. */
final class LossChart extends JPanel {
    private static final Dimension CHART_SIZE = new Dimension(300, 220);
    private static final Color GRID_COLOR = new Color(220, 227, 222);
    private static final Color CURVE_COLOR = new Color(25, 106, 80);
    private static final BasicStroke CURVE_STROKE = new BasicStroke(2.2f);
    private static final int LEFT_MARGIN = 48;
    private static final int RIGHT_MARGIN = 15;
    private static final int TOP_MARGIN = 20;
    private static final int BOTTOM_MARGIN = 35;
    private static final int GRID_STEPS = 4;
    private static final int LOSS_LABEL_X = 5;
    private static final int LOSS_LABEL_OFFSET = 5;
    private static final int ZERO_LABEL_X = 30;
    private static final int EPOCH_LABEL_OFFSET = 20;
    private static final int FINAL_LABEL_WIDTH = 80;
    private static final int SINGLE_POINT_RADIUS = 3;
    private static final double MINIMUM_Y_SCALE = 0.001;

    private List<Double> losses = List.of();

    LossChart() {
        setPreferredSize(CHART_SIZE);
        setBackground(Color.WHITE);
        getAccessibleContext().setAccessibleName("Training loss curve");
    }

    void setLosses(List<Double> values) {
        losses = List.copyOf(values);
        if (losses.isEmpty()) {
            getAccessibleContext().setAccessibleDescription("No training run yet.");
        }
        else {
            final String description = String.format(Locale.ROOT,
                    "%d epochs; first loss %.4f, final loss %.4f. Exact values are in the epoch table.",
                    losses.size(), losses.get(0), losses.get(losses.size() - 1));
            getAccessibleContext().setAccessibleDescription(description);
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        final Graphics2D canvas = (Graphics2D) graphics.create();
        try {
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (losses.isEmpty()) {
                canvas.setColor(Color.DARK_GRAY);
                canvas.drawString("Train a model to see its learning curve.", RIGHT_MARGIN, BOTTOM_MARGIN);
            }
            else {
                paintLosses(canvas);
            }
        }
        finally {
            canvas.dispose();
        }
    }

    private void paintLosses(Graphics2D canvas) {
        final int right = Math.max(LEFT_MARGIN + 1, getWidth() - RIGHT_MARGIN);
        final int bottom = Math.max(TOP_MARGIN + 1, getHeight() - BOTTOM_MARGIN);
        final double max = Math.max(MINIMUM_Y_SCALE,
                losses.stream().mapToDouble(Double::doubleValue).max().orElse(1));
        paintGrid(canvas, right, bottom, max);
        paintCurve(canvas, right, bottom, max);
    }

    private void paintGrid(Graphics2D canvas, int right, int bottom, double max) {
        canvas.setColor(GRID_COLOR);
        for (int index = 0; index <= GRID_STEPS; index++) {
            final int y = TOP_MARGIN + (bottom - TOP_MARGIN) * index / GRID_STEPS;
            canvas.drawLine(LEFT_MARGIN, y, right, y);
        }
        canvas.setColor(Color.DARK_GRAY);
        canvas.drawString(String.format(Locale.ROOT, "%.2f", max), LOSS_LABEL_X, TOP_MARGIN + LOSS_LABEL_OFFSET);
        canvas.drawString("0", ZERO_LABEL_X, bottom);
        canvas.drawString("1", LEFT_MARGIN, bottom + EPOCH_LABEL_OFFSET);
        final int finalLabelX = Math.max(LEFT_MARGIN + EPOCH_LABEL_OFFSET, right - FINAL_LABEL_WIDTH);
        canvas.drawString("Epoch " + losses.size(), finalLabelX, bottom + EPOCH_LABEL_OFFSET);
    }

    private void paintCurve(Graphics2D canvas, int right, int bottom, double max) {
        canvas.setColor(CURVE_COLOR);
        canvas.setStroke(CURVE_STROKE);
        final Path2D path = new Path2D.Double();
        path.moveTo(LEFT_MARGIN, yAt(losses.get(0), bottom, max));
        for (int index = 1; index < losses.size(); index++) {
            final double x = LEFT_MARGIN + (right - LEFT_MARGIN) * (double) index / (losses.size() - 1);
            path.lineTo(x, yAt(losses.get(index), bottom, max));
        }
        canvas.draw(path);
        if (losses.size() == 1) {
            final int diameter = 2 * SINGLE_POINT_RADIUS;
            canvas.fillOval(LEFT_MARGIN - SINGLE_POINT_RADIUS,
                    (int) yAt(losses.get(0), bottom, max) - SINGLE_POINT_RADIUS, diameter, diameter);
        }
    }

    private static double yAt(double loss, int bottom, double max) {
        return bottom - (bottom - TOP_MARGIN) * loss / max;
    }
}

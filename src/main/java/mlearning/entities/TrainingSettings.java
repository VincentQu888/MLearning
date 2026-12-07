package mlearning.entities;

public record TrainingSettings(int epochs, double learningRate) {
    public static final int SPLIT_SEED = 207;
    private static final int MAX_EPOCHS = 1000;
    private static final double MIN_RATE = 0.001;
    private static final double MAX_RATE = 0.1;

    public TrainingSettings {
        if (epochs < 1 || epochs > MAX_EPOCHS) {
            throw new IllegalArgumentException("Epochs must be between 1 and 1000.");
        }
        if (!Double.isFinite(learningRate) || learningRate < MIN_RATE || learningRate > MAX_RATE) {
            throw new IllegalArgumentException("Learning rate must be between 0.001 and 0.1.");
        }
    }
}

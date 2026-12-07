package mlearning.entities;

public record Layer(Type type, int neurons, Activation activation) {
    private static final int MAX_NEURONS = 32;

    public Layer {
        if (type == null || activation == null || neurons < 1 || neurons > MAX_NEURONS) {
            throw new IllegalArgumentException(
                    "Each layer needs a type, activation, and 1-32 neurons.");
        }
        if (!supportsActivation(type, activation)) {
            throw new IllegalArgumentException(
                    "Use no activation for input, tanh/ReLU for hidden, and softmax for output.");
        }
    }

    private static boolean supportsActivation(Type type, Activation activation) {
        return switch (type) {
            case INPUT -> activation == Activation.NONE;
            case OUTPUT -> activation == Activation.SOFTMAX;
            case DENSE -> activation == Activation.TANH || activation == Activation.RELU;
        };
    }

    public enum Type {
        INPUT,
        DENSE,
        OUTPUT
    }

    public enum Activation {
        NONE,
        TANH,
        RELU,
        SOFTMAX
    }
}

package mlearning.desktop;

import java.awt.Font;
import java.util.List;

import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.FontUIResource;

/** Native platform look and feel with readable, consistent Swing fonts. */
public final class SwingAppearance {
    private static final List<String> FONT_COMPONENTS =
            List.of(
                    "Button",
                    "Label",
                    "ComboBox",
                    "CheckBox",
                    "TextArea",
                    "TextField",
                    "FormattedTextField",
                    "Spinner",
                    "List",
                    "Table",
                    "TableHeader",
                    "TitledBorder",
                    "TabbedPane",
                    "ToolTip");

    private SwingAppearance() {
    }

    /** Installs the platform look and feel and readable control fonts. */
    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        }
        catch (ReflectiveOperationException | UnsupportedLookAndFeelException exception) {
            System.getLogger(SwingAppearance.class.getName())
                    .log(
                            System.Logger.Level.WARNING,
                            "Using Swing's default look and feel",
                            exception);
        }
        final FontUIResource font = new FontUIResource(Font.SANS_SERIF, Font.PLAIN, 13);
        for (String component : FONT_COMPONENTS) {
            UIManager.put(component + ".font", font);
        }
    }
}

package mlearning.desktop;

import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.FontUIResource;
import java.awt.Font;

/** Native platform look and feel with readable, consistent Swing fonts. */
public final class SwingAppearance {
    private SwingAppearance() { }

    public static void install() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (ReflectiveOperationException | UnsupportedLookAndFeelException exception) {
            System.getLogger(SwingAppearance.class.getName()).log(System.Logger.Level.WARNING, "Using Swing's default look and feel", exception);
        }
        FontUIResource font = new FontUIResource(Font.SANS_SERIF, Font.PLAIN, 13);
        for (String component : new String[]{"Button", "Label", "ComboBox", "CheckBox", "TextArea", "TextField", "FormattedTextField",
                "Spinner", "List", "Table", "TableHeader", "TitledBorder", "TabbedPane", "ToolTip"}) {
            UIManager.put(component + ".font", font);
        }
    }
}

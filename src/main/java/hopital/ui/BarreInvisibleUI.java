package hopital.ui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;

public class BarreInvisibleUI extends BasicScrollBarUI {

    public static ComponentUI createUI(JComponent component) {
        return new BarreInvisibleUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        scrollbar.setUnitIncrement(16);
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return boutonVide();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return boutonVide();
    }

    private static JButton boutonVide() {
        JButton bouton = new JButton();
        Dimension zero = new Dimension(0, 0);
        bouton.setPreferredSize(zero);
        bouton.setMinimumSize(zero);
        bouton.setMaximumSize(zero);
        return bouton;
    }

    @Override
    protected void paintTrack(Graphics graphics, JComponent component, Rectangle trackBounds) {
    }

    @Override
    protected void paintThumb(Graphics graphics, JComponent component, Rectangle thumbBounds) {
    }

    @Override
    public Dimension getPreferredSize(JComponent component) {
        return new Dimension(0, 0);
    }

    @Override
    public Dimension getMinimumSize(JComponent component) {
        return new Dimension(0, 0);
    }

    @Override
    public Dimension getMaximumSize(JComponent component) {
        return new Dimension(0, 0);
    }
}

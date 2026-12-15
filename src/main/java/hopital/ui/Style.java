package hopital.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;

/** Couleurs et petits composants communs à tous les écrans (bleu ciel, blanc, crème, vert sauge). */
public final class Style {

    public static final Color FOND = new Color(0xD8, 0xEE, 0xF6);
    public static final Color BLANC = Color.WHITE;
    public static final Color CREME = new Color(0xFB, 0xF3, 0xE8);
    public static final Color VERT_SAUGE = new Color(0x86, 0xC6, 0xB2);
    public static final Color VERT_TEXTE = new Color(0x1E, 0x6F, 0x50);
    public static final Color BLEU = new Color(0x42, 0x85, 0xAC);
    public static final Color BLEU_FONCE = new Color(0x23, 0x52, 0x70);
    public static final Color BORDURE = new Color(0xB9, 0xD7, 0xE6);
    public static final Color ROUGE = new Color(0xC9, 0x4A, 0x4A);
    public static final Color ROSE_FOND = new Color(0xFF, 0xDD, 0xE0);
    public static final Color ORANGE = new Color(0xD9, 0x82, 0x2B);
    public static final Color ORANGE_FOND = new Color(0xFF, 0xE8, 0xBF);
    public static final Color TURQUOISE = new Color(0x0D, 0x94, 0x88);
    public static final Color GRILLE = new Color(0xDC, 0xE8, 0xEE);

    private Style() {
    }

    public static Font police(int style, int taille) {
        return new Font("SansSerif", style, taille);
    }

    /** Bordure arrondie fine avec marge intérieure. */
    public static Border carte(int marge) {
        return new CompoundBorder(new LineBorder(BORDURE, 1, true), new EmptyBorder(marge, marge + 2, marge, marge + 2));
    }

    public static JButton bouton(String texte, Color fond, Color texteCouleur) {
        JButton b = new JButton(texte);
        b.setFont(police(Font.BOLD, 12));
        b.setBackground(fond);
        b.setForeground(texteCouleur);
        b.setFocusPainted(false);
        b.setBorder(new CompoundBorder(new LineBorder(fond.darker(), 1, true), new EmptyBorder(7, 14, 7, 14)));
        return b;
    }

    public static JLabel titre(String texte, Color couleur, int taille) {
        JLabel l = new JLabel(texte);
        l.setFont(police(Font.BOLD, taille));
        l.setForeground(couleur);
        return l;
    }

    /** Tableau lisible : en-tête bleu clair, lignes fines, aucune édition possible. */
    public static void styliserTable(JTable table) {
        table.setRowHeight(25);
        table.setFont(police(Font.PLAIN, 12));
        table.setForeground(new Color(0x2B, 0x3A, 0x45));
        table.setBackground(BLANC);
        table.setGridColor(GRILLE);
        table.setShowGrid(true);
        table.setIntercellSpacing(new java.awt.Dimension(1, 1));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(new Color(0xCF, 0xE6, 0xF2));
        table.setSelectionForeground(BLEU_FONCE);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JTableHeader entete = table.getTableHeader();
        entete.setReorderingAllowed(false);
        entete.setDefaultRenderer(new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object valeur, boolean sel,
                                                           boolean focus, int ligne, int colonne) {
                super.getTableCellRendererComponent(t, valeur, false, false, ligne, colonne);
                setBackground(FOND);
                setForeground(BLEU_FONCE);
                setFont(police(Font.BOLD, 11));
                setHorizontalAlignment(SwingConstants.CENTER);
                setBorder(new CompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 1, BORDURE),
                        new EmptyBorder(4, 4, 4, 4)));
                return this;
            }
        });
    }

    public static JScrollPane defilement(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(new LineBorder(BORDURE, 1));
        scroll.getViewport().setBackground(BLANC);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }
}

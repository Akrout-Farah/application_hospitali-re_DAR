package hopital.ui;

import hopital.model.Mesure;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Courbe des derniers relevés : une ligne verte, un point par relevé, des repères en °C (ou en bpm)
 * en haut et en bas. Passer la souris sur un point affiche la date et les valeurs.
 */
public class CourbeVitale extends JPanel {
    private static final long serialVersionUID = 1L;

    public enum Grandeur { TEMPERATURE, POULS }

    public static final int MAX_POINTS = 30;
    private static final Color COULEUR_TEMPERATURE = new Color(0x0D, 0x94, 0x88);
    private static final Color COULEUR_POULS = new Color(0xD9, 0x54, 0x6B);
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_HEURE_COURTE = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final DateTimeFormatter DATE_HEURE_LONGUE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private List<Mesure> mesures = List.of();
    private Grandeur grandeur = Grandeur.TEMPERATURE;
    private int survol = -1;
    private int[] xPoints = new int[0];
    private int[] yPoints = new int[0];

    public CourbeVitale(Grandeur grandeur) {
        this.grandeur = grandeur;
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(700, 135));
        MouseAdapter souris = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int proche = -1;
                int meilleure = 16;
                for (int i = 0; i < xPoints.length; i++) {
                    int distance = Math.abs(e.getX() - xPoints[i]);
                    if (distance < meilleure) {
                        meilleure = distance;
                        proche = i;
                    }
                }
                if (proche != survol) {
                    survol = proche;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (survol != -1) {
                    survol = -1;
                    repaint();
                }
            }
        };
        addMouseMotionListener(souris);
        addMouseListener(souris);
    }

    public void setGrandeur(Grandeur nouvelle) {
        grandeur = nouvelle;
        survol = -1;
        repaint();
    }

    /** Reçoit les mesures dans n'importe quel ordre ; seules les 30 plus récentes sont tracées. */
    public void mettreAJour(List<Mesure> nouvelles) {
        List<Mesure> triees = new ArrayList<>(nouvelles);
        triees.sort(Comparator.comparing(Mesure::getDateMesure));
        if (triees.size() > MAX_POINTS) {
            triees = new ArrayList<>(triees.subList(triees.size() - MAX_POINTS, triees.size()));
        }
        mesures = triees;
        survol = -1;
        repaint();
    }

    private double valeur(Mesure m) {
        return grandeur == Grandeur.TEMPERATURE ? m.getTemperature() : m.getFrequenceCardiaque();
    }

    private String formater(double v) {
        return grandeur == Grandeur.TEMPERATURE
                ? String.format(Locale.FRANCE, "%.1f °C", v)
                : String.format(Locale.FRANCE, "%.0f bpm", v);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int gauche = 58;
        int droite = getWidth() - 18;
        int haut = 16;
        int bas = getHeight() - 26;
        if (bas - haut < 20 || droite - gauche < 20) {
            g.dispose();
            return;
        }

        g.setColor(new Color(0xE8, 0xEF, 0xF3));
        for (int i = 0; i < 4; i++) {
            int y = haut + (bas - haut) * i / 3;
            g.drawLine(gauche, y, droite, y);
        }

        if (mesures.isEmpty()) {
            xPoints = new int[0];
            yPoints = new int[0];
            g.setFont(Style.police(java.awt.Font.PLAIN, 12));
            g.setColor(Color.GRAY);
            g.drawString(grandeur == Grandeur.TEMPERATURE
                    ? "Aucun relevé de température pour le moment."
                    : "Aucun relevé de pouls pour le moment.", gauche + 12, (haut + bas) / 2);
            g.dispose();
            return;
        }

        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (Mesure m : mesures) {
            min = Math.min(min, valeur(m));
            max = Math.max(max, valeur(m));
        }
        double marge = grandeur == Grandeur.TEMPERATURE ? 0.2 : 4;
        double ecartMini = grandeur == Grandeur.TEMPERATURE ? 0.6 : 12;
        min -= marge;
        max += marge;
        if (max - min < ecartMini) {
            double milieu = (max + min) / 2;
            min = milieu - ecartMini / 2;
            max = milieu + ecartMini / 2;
        }

        g.setFont(Style.police(java.awt.Font.PLAIN, 10));
        g.setColor(Style.BLEU);
        g.drawString(formater(max), 4, haut + 4);
        g.drawString(formater(min), 4, bas);

        Color couleur = grandeur == Grandeur.TEMPERATURE ? COULEUR_TEMPERATURE : COULEUR_POULS;
        int n = mesures.size();
        xPoints = new int[n];
        yPoints = new int[n];
        for (int i = 0; i < n; i++) {
            xPoints[i] = n == 1 ? (gauche + droite) / 2 : gauche + (droite - gauche) * i / (n - 1);
            yPoints[i] = bas - (int) ((valeur(mesures.get(i)) - min) / (max - min) * (bas - haut));
        }
        g.setColor(couleur);
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 1; i < n; i++) {
            g.drawLine(xPoints[i - 1], yPoints[i - 1], xPoints[i], yPoints[i]);
        }
        for (int i = 0; i < n; i++) {
            int rayon = i == survol ? 6 : 4;
            g.fillOval(xPoints[i] - rayon, yPoints[i] - rayon, rayon * 2, rayon * 2);
        }

        // Repères de temps sous la courbe
        g.setFont(Style.police(java.awt.Font.PLAIN, 10));
        g.setColor(Color.GRAY);
        LocalDateTime premiere = mesures.get(0).getDateMesure();
        LocalDateTime derniere = mesures.get(n - 1).getDateMesure();
        boolean memeJour = premiere.toLocalDate().equals(derniere.toLocalDate());
        DateTimeFormatter format = memeJour ? HEURE : DATE_HEURE_COURTE;
        g.drawString(premiere.format(format), gauche, getHeight() - 8);
        if (n > 1) {
            String fin = derniere.format(format);
            g.drawString(fin, droite - g.getFontMetrics().stringWidth(fin), getHeight() - 8);
        }

        if (survol >= 0 && survol < n) dessinerInfoBulle(g, survol);
        g.dispose();
    }

    private void dessinerInfoBulle(Graphics2D g, int i) {
        Mesure m = mesures.get(i);
        String texte = m.getDateMesure().format(DATE_HEURE_LONGUE) + "   "
                + String.format(Locale.FRANCE, "%.1f °C", m.getTemperature())
                + "  ·  " + m.getFrequenceCardiaque() + " bpm";
        g.setFont(Style.police(java.awt.Font.BOLD, 11));
        FontMetrics fm = g.getFontMetrics();
        int largeur = fm.stringWidth(texte) + 16;
        int hauteur = fm.getHeight() + 8;
        int x = Math.max(4, Math.min(xPoints[i] - largeur / 2, getWidth() - largeur - 4));
        int y = yPoints[i] - hauteur - 10;
        if (y < 2) y = yPoints[i] + 12;
        g.setColor(new Color(0x23, 0x52, 0x70, 235));
        g.fillRoundRect(x, y, largeur, hauteur, 10, 10);
        g.setColor(Color.WHITE);
        g.drawString(texte, x + 8, y + hauteur - 7);
    }
}

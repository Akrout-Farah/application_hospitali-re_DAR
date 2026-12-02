package hopital.ui;

import hopital.db.HopitalDAO;
import hopital.model.Alerte;
import hopital.model.Mesure;
import hopital.model.Patient;
import hopital.tcp.ServeurTCP;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

public class FenetrePrincipale extends JFrame {
    // Palette claire inspirée de l'image "L'HÔPITAL"
    private static final Color FOND_CIEL = new Color(216, 238, 246);
    private static final Color FOND_CREME = new Color(248, 242, 232);
    private static final Color CARTE_BLANCHE = new Color(255, 255, 255);
    private static final Color LIGNE_ALTERNEE = new Color(244, 249, 248);
    private static final Color BORDURE_DOUCE = new Color(196, 218, 212);
    private static final Color OMBRE_LEGERE = new Color(152, 182, 194, 95);

    private static final Color VERT_SAUGE = new Color(134, 198, 178);
    private static final Color VERT_FONCE = new Color(46, 112, 95);
    private static final Color BLEU_HOPITAL = new Color(66, 133, 172);
    private static final Color BLEU_DOUX = new Color(173, 214, 230);
    private static final Color ROUGE_TITRE = new Color(196, 58, 58);

    private static final Color TEXTE_SOMBRE = new Color(44, 56, 66);
    private static final Color TEXTE_GRIS = new Color(108, 124, 134);

    private static final double TEMP_CRITIQUE = 39.0;
    private static final int FC_CRITIQUE = 150;
    private static final double TEMP_ATTENTION = 38.0;
    private static final int FC_ATTENTION = 120;
    private static final int DELAI_VERIFICATION_TCP_MS = 1_000;

    private final HopitalDAO dao = new HopitalDAO();
    private final DateTimeFormatter formatDate = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");

    private final DefaultTableModel modelPatients = new DefaultTableModel(
            new Object[]{"ID", "Nom", "Age", "Temperature", "Freq. cardiaque", "Etat"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable tablePatients = new JTable(modelPatients);
    private final DefaultListModel<String> modelHistorique = new DefaultListModel<>();
    private final DefaultListModel<String> modelAlertes = new DefaultListModel<>();
    private final JLabel labelHistorique = new JLabel("📈 Historique : sélectionne un patient");
    private final JLabel statut = new JLabel("🗄 MySQL : vérification…");
    private final JLabel statutTcp = new JLabel("📡 TCP : vérification…");
    private final JLabel badgeDerniereMiseAJour =
            new JLabel("⏱ Dernière mise à jour : --:--:--", SwingConstants.CENTER);

    public FenetrePrincipale() {
        super("Smart Hospital Monitoring System");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1120, 740);
        setMinimumSize(new Dimension(920, 600));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(0, 12));
        getContentPane().setBackground(FOND_CIEL);

        // En-tête clair et apaisant avec léger relief 3D
        PanneauBanniereDouce haut = new PanneauBanniereDouce();
        haut.setLayout(new BorderLayout(20, 0));
        haut.setBorder(new EmptyBorder(16, 22, 18, 22));

        JPanel blocTitre = new JPanel();
        blocTitre.setLayout(new BoxLayout(blocTitre, BoxLayout.Y_AXIS));
        blocTitre.setOpaque(false);

        JLabel titre = new JLabel("🏥 Smart Hospital Monitoring System");
        titre.setFont(new Font("Segoe UI", Font.BOLD, 24));
        titre.setForeground(ROUGE_TITRE);

        JLabel sousTitre = new JLabel(
            "Source : capteurs TCP (port " + ServeurTCP.PORT_TCP + ") • Suivi en direct des constantes vitales");
        sousTitre.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        sousTitre.setForeground(TEXTE_SOMBRE);
        sousTitre.setBorder(new EmptyBorder(3, 2, 0, 0));

        blocTitre.add(titre);
        blocTitre.add(sousTitre);

        JButton boutonRafraichir = new JButton("🔄 Rafraîchir");
        styliserBoutonDoux3D(boutonRafraichir, BLEU_DOUX, BLEU_HOPITAL, TEXTE_SOMBRE);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        actions.add(boutonRafraichir);

        haut.add(blocTitre, BorderLayout.CENTER);
        haut.add(actions, BorderLayout.EAST);

        JPanel margeHaut = new JPanel(new BorderLayout());
        margeHaut.setOpaque(false);
        margeHaut.setBorder(new EmptyBorder(14, 16, 0, 16));
        margeHaut.add(haut, BorderLayout.CENTER);
        add(margeHaut, BorderLayout.NORTH);

        // Tableau patients clair et lisible
        tablePatients.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        tablePatients.setRowHeight(42);
        tablePatients.setFillsViewportHeight(true);
        tablePatients.setShowVerticalLines(false);
        tablePatients.setShowHorizontalLines(true);
        tablePatients.setIntercellSpacing(new Dimension(0, 1));
        tablePatients.setBackground(CARTE_BLANCHE);
        tablePatients.setForeground(TEXTE_SOMBRE);
        tablePatients.setSelectionBackground(BLEU_DOUX);
        tablePatients.setSelectionForeground(TEXTE_SOMBRE);
        tablePatients.setGridColor(new Color(224, 235, 232));

        tablePatients.getTableHeader().setBackground(VERT_SAUGE);
        tablePatients.getTableHeader().setForeground(TEXTE_SOMBRE);
        tablePatients.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 14));
        tablePatients.getTableHeader().setReorderingAllowed(false);
        tablePatients.getTableHeader().setPreferredSize(new Dimension(0, 38));
        tablePatients.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, BORDURE_DOUCE));

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(
                        table, value, isSelected, hasFocus, row, column);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                setHorizontalAlignment(column == 0 || column == 2 ? SwingConstants.CENTER : SwingConstants.LEFT);

                if (isSelected) {
                    c.setBackground(BLEU_DOUX);
                    c.setForeground(TEXTE_SOMBRE);
                } else {
                    c.setBackground(row % 2 == 0 ? CARTE_BLANCHE : LIGNE_ALTERNEE);
                    c.setForeground(column == 3 || column == 4 ? VERT_FONCE : TEXTE_SOMBRE);
                }
                return c;
            }
        };

        for (int i = 0; i < 5; i++) {
            tablePatients.getColumnModel().getColumn(i).setCellRenderer(cellRenderer);
        }

        // Colonne 5 : pastille sobre avec relief léger
        tablePatients.getColumnModel().getColumn(5).setCellRenderer((table, value, isSelected, hasFocus, row, column) -> {
            String etat = String.valueOf(value);
            Color fondBadge;
            Color texteBadge;
            if ("CRITIQUE".equals(etat)) {
                fondBadge = new Color(252, 218, 218);
                texteBadge = new Color(155, 36, 36);
            } else if ("ATTENTION".equals(etat)) {
                fondBadge = new Color(254, 236, 199);
                texteBadge = new Color(146, 86, 18);
            } else if ("NORMAL".equals(etat)) {
                fondBadge = new Color(212, 240, 229);
                texteBadge = VERT_FONCE;
            } else {
                fondBadge = FOND_CREME;
                texteBadge = TEXTE_GRIS;
            }

            PastilleEtat3D badge = new PastilleEtat3D(etat, fondBadge, texteBadge);
            JPanel wrapper = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 7));
            wrapper.setOpaque(true);
            wrapper.setBackground(isSelected
                    ? BLEU_DOUX
                    : (row % 2 == 0 ? CARTE_BLANCHE : LIGNE_ALTERNEE));
            wrapper.add(badge);
            return wrapper;
        });

        // Listes Historique & Alertes
        JList<String> listeHistorique = new JList<>(modelHistorique);
        styliserListeClaire(listeHistorique, BLEU_HOPITAL);
        PanneauCarteClaire3D panneauHistorique = creerCarteClaire3D(
                labelHistorique, creerScrollPaneClair(listeHistorique));

        JList<String> listeAlertes = new JList<>(modelAlertes);
        styliserListeClaire(listeAlertes, ROUGE_TITRE);
        PanneauCarteClaire3D panneauAlertes = creerCarteClaire3D(
                creerTitreSection("🔔 Alertes récentes"),
                creerScrollPaneClair(listeAlertes));

        PanneauCarteClaire3D panneauPatients = creerCarteClaire3D(
                creerTitreSection("🩺 Patients suivis"),
                creerScrollPaneClair(tablePatients));

        JSplitPane bas = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, panneauHistorique, panneauAlertes);
        bas.setResizeWeight(0.5);
        styliserSeparateurClair(bas);

        JSplitPane centre = new JSplitPane(JSplitPane.VERTICAL_SPLIT, panneauPatients, bas);
        centre.setResizeWeight(0.6);
        styliserSeparateurClair(centre);

        JPanel margeCentre = new JPanel(new BorderLayout());
        margeCentre.setOpaque(false);
        margeCentre.setBorder(new EmptyBorder(0, 16, 0, 16));
        margeCentre.add(centre, BorderLayout.CENTER);
        add(margeCentre, BorderLayout.CENTER);

        // Barre de statut inférieure douce
        JPanel barreStatut = new JPanel(new BorderLayout());
        barreStatut.setBackground(FOND_CREME);
        barreStatut.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDURE_DOUCE),
                new EmptyBorder(9, 20, 9, 20)));

        statut.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        statut.setForeground(TEXTE_GRIS);
        statutTcp.setFont(new Font("Segoe UI", Font.BOLD, 13));
        statutTcp.setForeground(TEXTE_GRIS);
        badgeDerniereMiseAJour.setFont(new Font("Segoe UI", Font.BOLD, 12));
        badgeDerniereMiseAJour.setForeground(BLEU_HOPITAL);
        badgeDerniereMiseAJour.setOpaque(true);
        badgeDerniereMiseAJour.setBackground(CARTE_BLANCHE);
        badgeDerniereMiseAJour.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDURE_DOUCE),
                new EmptyBorder(4, 10, 4, 10)));

        JLabel legende = new JLabel("Attention > " + TEMP_ATTENTION + "°C / " + FC_ATTENTION
                + " bpm  •  Critique > " + TEMP_CRITIQUE + "°C / " + FC_CRITIQUE + " bpm");
        legende.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        legende.setForeground(TEXTE_GRIS);

        JPanel diagnostics = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 0));
        diagnostics.setOpaque(false);
        diagnostics.add(statutTcp);
        diagnostics.add(statut);
        barreStatut.add(diagnostics, BorderLayout.WEST);
        barreStatut.add(badgeDerniereMiseAJour, BorderLayout.CENTER);
        barreStatut.add(legende, BorderLayout.EAST);
        add(barreStatut, BorderLayout.SOUTH);

        // Actions
        boutonRafraichir.addActionListener(e -> rafraichir());
        tablePatients.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                afficherHistorique();
            }
        });

        // Rafraîchissement automatique toutes les 3 secondes
        new javax.swing.Timer(3000, e -> rafraichir()).start();
        rafraichir();
    }

    private void styliserBoutonDoux3D(JButton bouton, Color fond, Color bordure, Color texte) {
        bouton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        bouton.setForeground(texte);
        bouton.setFocusPainted(false);
        bouton.setContentAreaFilled(false);
        bouton.setOpaque(false);
        bouton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bouton.setBorder(new EmptyBorder(10, 16, 12, 16));

        bouton.setUI(new javax.swing.plaf.basic.BasicButtonUI() {
            @Override
            public void paint(Graphics g, JComponent c) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int w = c.getWidth();
                int h = c.getHeight();
                boolean pressed = bouton.getModel().isPressed();
                boolean hovered = bouton.getModel().isRollover();

                int offsetY = pressed ? 2 : 0;
                int shadowH = pressed ? 1 : 3;

                // Ombre douce en bas pour l'effet relief
                g2.setColor(OMBRE_LEGERE);
                g2.fill(new RoundRectangle2D.Float(1, h - shadowH, w - 2, shadowH, 11, 11));

                Color hautBouton = hovered ? fond.brighter() : CARTE_BLANCHE;
                Color basBouton = hovered ? fond : fond;
                g2.setPaint(new GradientPaint(0, offsetY, hautBouton, 0, h - 2 + offsetY, basBouton));
                g2.fill(new RoundRectangle2D.Float(0, offsetY, w, h - 2, 11, 11));

                g2.setColor(bordure);
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(new RoundRectangle2D.Float(0.6f, offsetY + 0.6f, w - 1.2f, h - 3.2f, 11, 11));

                g2.dispose();
                g.translate(0, offsetY);
                super.paint(g, c);
            }
        });
    }

    private void styliserListeClaire(JList<String> liste, Color couleurPremiereLigne) {
        liste.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        liste.setBackground(CARTE_BLANCHE);
        liste.setForeground(TEXTE_SOMBRE);
        liste.setFixedCellHeight(35);
        liste.setCellRenderer((ListCellRenderer<String>) (list, value, index, isSelected, cellHasFocus) -> {
            JLabel item = new JLabel(value);
            item.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            item.setOpaque(true);
            item.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(232, 240, 238)),
                    new EmptyBorder(0, 12, 0, 12)));

            if (isSelected) {
                item.setBackground(BLEU_DOUX);
                item.setForeground(TEXTE_SOMBRE);
            } else {
                item.setBackground(index % 2 == 0 ? CARTE_BLANCHE : LIGNE_ALTERNEE);
                item.setForeground(index == 0 ? couleurPremiereLigne : TEXTE_SOMBRE);
            }
            return item;
        });
    }

    private JScrollPane creerScrollPaneClair(Component contenu) {
        JScrollPane scrollPane = new JScrollPane(contenu);
        scrollPane.setBorder(BorderFactory.createLineBorder(BORDURE_DOUCE, 1));
        scrollPane.getViewport().setBackground(CARTE_BLANCHE);
        return scrollPane;
    }

    private PanneauCarteClaire3D creerCarteClaire3D(JLabel titre, Component contenu) {
        PanneauCarteClaire3D carte = new PanneauCarteClaire3D();
        carte.setLayout(new BorderLayout(0, 10));
        carte.setBorder(new EmptyBorder(14, 16, 17, 17));

        titre.setFont(new Font("Segoe UI", Font.BOLD, 16));
        titre.setForeground(BLEU_HOPITAL);
        carte.add(titre, BorderLayout.NORTH);
        carte.add(contenu, BorderLayout.CENTER);
        return carte;
    }

    private JLabel creerTitreSection(String texte) {
        return new JLabel(texte);
    }

    private void styliserSeparateurClair(JSplitPane separateur) {
        separateur.setBorder(BorderFactory.createEmptyBorder());
        separateur.setDividerSize(10);
        separateur.setOpaque(false);
    }

    private void rafraichir() {
        int idSelectionne = patientSelectionne();
        verifierServeurTcp();
        statut.setText("🗄 MySQL : vérification…");
        statut.setForeground(TEXTE_GRIS);

        new SwingWorker<SnapshotDonnees, Void>() {
            @Override
            protected SnapshotDonnees doInBackground() throws SQLException {
                List<Patient> patients = dao.getPatients();
                List<LignePatient> lignes = new ArrayList<>();
                for (Patient p : patients) {
                    List<Mesure> mesures = dao.getMesures(p.getId());
                    if (mesures.isEmpty()) {
                        lignes.add(new LignePatient(p.getId(), p.getNom(), p.getAge(),
                                "-", "-", "AUCUNE MESURE"));
                    } else {
                        Mesure m = mesures.get(0);
                        lignes.add(new LignePatient(p.getId(), p.getNom(), p.getAge(),
                                m.getTemperature() + " °C",
                                m.getFrequenceCardiaque() + " bpm",
                                etat(m)));
                    }
                }
                List<Alerte> alertes = dao.getAlertes();
                return new SnapshotDonnees(lignes, alertes);
            }

            @Override
            protected void done() {
                try {
                    SnapshotDonnees data = get();
                    modelPatients.setRowCount(0);
                    for (LignePatient l : data.lignes) {
                        modelPatients.addRow(new Object[]{
                                l.id, l.nom, l.age, l.temperature, l.frequence, l.etat
                        });
                    }

                    for (int i = 0; i < modelPatients.getRowCount(); i++) {
                        if ((Integer) modelPatients.getValueAt(i, 0) == idSelectionne) {
                            tablePatients.setRowSelectionInterval(i, i);
                            break;
                        }
                    }

                    afficherAlertes(data.alertes);
                    if (patientSelectionne() != -1) {
                        afficherHistorique();
                    }
                    mettreAJourStatutBase("connecté", true);
                    badgeDerniereMiseAJour.setText("⏱ Dernière mise à jour : "
                            + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    mettreAJourStatutBase("erreur : " + cause.getMessage(), false);
                }
            }
        }.execute();
    }

    private void verifierServeurTcp() {
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                try (Socket socket = new Socket()) {
                   socket.connect(new InetSocketAddress("127.0.0.1", ServeurTCP.PORT_TCP),
        DELAI_VERIFICATION_TCP_MS);
                    socket.setSoTimeout(DELAI_VERIFICATION_TCP_MS);
                    try (BufferedWriter out = new BufferedWriter(
                                 new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                         BufferedReader in = new BufferedReader(
                                 new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
                        out.write("PING");
                        out.newLine();
                        out.flush();
                        return "PONG".equals(in.readLine());
                    }
                } catch (IOException e) {
                    return false;
                }
            }

            @Override
            protected void done() {
                try {
                    boolean disponible = get();
                    statutTcp.setText(disponible
                            ? "📡 TCP : serveur disponible"
                            : "📡 TCP : serveur non joignable");
                    statutTcp.setForeground(disponible ? VERT_FONCE : ROUGE_TITRE);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    statutTcp.setText("📡 TCP : vérification interrompue");
                    statutTcp.setForeground(ROUGE_TITRE);
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    statutTcp.setText("📡 TCP : erreur de contrôle — " + cause.getMessage());
                    statutTcp.setForeground(ROUGE_TITRE);
                }
            }
        }.execute();
    }

    private void mettreAJourStatutBase(String message, boolean disponible) {
        statut.setText("🗄 MySQL : " + message);
        statut.setForeground(disponible ? VERT_FONCE : ROUGE_TITRE);
    }

    private void afficherHistorique() {
        int id = patientSelectionne();
        if (id == -1) {
            modelHistorique.clear();
            labelHistorique.setText("📈 Historique : sélectionne un patient");
            return;
        }

        String nom = nomPatient(id);
        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() throws SQLException {
                List<String> items = new ArrayList<>();
                for (Mesure m : dao.getMesures(id)) {
                    items.add(m.getDateMesure().format(formatDate)
                            + "  •  " + m.getTemperature() + " °C  |  " + m.getFrequenceCardiaque() + " bpm");
                }
                return items;
            }

            @Override
            protected void done() {
                try {
                    labelHistorique.setText("📈 Historique de " + nom);
                    modelHistorique.clear();
                    for (String item : get()) {
                        modelHistorique.addElement(item);
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    mettreAJourStatutBase("erreur : " + cause.getMessage(), false);
                }
            }
        }.execute();
    }

    private void afficherAlertes(List<Alerte> alertes) {
        modelAlertes.clear();
        for (Alerte a : alertes) {
            modelAlertes.addElement(a.getDateAlerte().format(formatDate)
                    + " — " + nomPatient(a.getPatientId()) + " : " + a.getMessage());
        }
    }

    private String etat(Mesure m) {
        if (m.getTemperature() > TEMP_CRITIQUE || m.getFrequenceCardiaque() > FC_CRITIQUE) {
            return "CRITIQUE";
        }
        if (m.getTemperature() > TEMP_ATTENTION || m.getFrequenceCardiaque() > FC_ATTENTION) {
            return "ATTENTION";
        }
        return "NORMAL";
    }

    private int patientSelectionne() {
        int ligne = tablePatients.getSelectedRow();
        if (ligne == -1) {
            return -1;
        }
        return (Integer) modelPatients.getValueAt(ligne, 0);
    }

    private String nomPatient(int id) {
        for (int i = 0; i < modelPatients.getRowCount(); i++) {
            if ((Integer) modelPatients.getValueAt(i, 0) == id) {
                return String.valueOf(modelPatients.getValueAt(i, 1));
            }
        }
        return "patient " + id;
    }

    private static final class LignePatient {
        final int id;
        final String nom;
        final int age;
        final String temperature;
        final String frequence;
        final String etat;

        LignePatient(int id, String nom, int age, String temperature, String frequence, String etat) {
            this.id = id;
            this.nom = nom;
            this.age = age;
            this.temperature = temperature;
            this.frequence = frequence;
            this.etat = etat;
        }
    }

    private static final class SnapshotDonnees {
        final List<LignePatient> lignes;
        final List<Alerte> alertes;

        SnapshotDonnees(List<LignePatient> lignes, List<Alerte> alertes) {
            this.lignes = lignes;
            this.alertes = alertes;
        }
    }

    private static class PanneauCarteClaire3D extends JPanel {
        PanneauCarteClaire3D() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int arc = 16;
            int shadow = 3;

            g2.setColor(OMBRE_LEGERE);
            g2.fill(new RoundRectangle2D.Float(shadow, shadow, w - shadow, h - shadow, arc, arc));

            g2.setPaint(new GradientPaint(0, 0, CARTE_BLANCHE, 0, h - shadow, FOND_CREME));
            g2.fill(new RoundRectangle2D.Float(0, 0, w - shadow, h - shadow, arc, arc));

            g2.setColor(BORDURE_DOUCE);
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(new RoundRectangle2D.Float(0.6f, 0.6f, w - shadow - 1.2f, h - shadow - 1.2f, arc, arc));

            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class PanneauBanniereDouce extends JPanel {
        PanneauBanniereDouce() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int arc = 18;

            g2.setColor(OMBRE_LEGERE);
            g2.fill(new RoundRectangle2D.Float(3, 4, w - 3, h - 4, arc, arc));

            g2.setPaint(new GradientPaint(0, 0, CARTE_BLANCHE, w, h, new Color(214, 238, 229)));
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 3, h - 4, arc, arc));

            g2.setColor(BORDURE_DOUCE);
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new RoundRectangle2D.Float(0.6f, 0.6f, w - 4.2f, h - 5.2f, arc, arc));

            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class PastilleEtat3D extends JLabel {
        private final Color fond;

        PastilleEtat3D(String texte, Color fond, Color texteCouleur) {
            super(texte, SwingConstants.CENTER);
            this.fond = fond;
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setForeground(texteCouleur);
            setBorder(new EmptyBorder(4, 11, 5, 11));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            g2.setColor(OMBRE_LEGERE);
            g2.fill(new RoundRectangle2D.Float(0, 2, w, h - 2, h, h));

            g2.setPaint(new GradientPaint(0, 0, fond.brighter(), 0, h - 2, fond.darker()));
            g2.fill(new RoundRectangle2D.Float(0, 0, w, h - 2, h, h));

            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new FenetrePrincipale().setVisible(true));
    }
}
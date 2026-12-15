package hopital.ui;

import hopital.jms.AlerteJmsConsumer;
import hopital.model.Alerte;
import hopital.model.EtatVital;
import hopital.model.PatientSurveille;
import hopital.model.TableauDeBord;
import hopital.model.Utilisateur;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Espace administrateur : tableau de bord de l'hôpital.
 *  - six chiffres clés ;
 *  - les patients à surveiller (état critique ou attention) ;
 *  - les dernières alertes, avec température et pouls.
 * La page se met à jour toute seule.
 */
public class InterfaceSystemeHopital extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int PERIODE_ACTUALISATION_MS = 5_000;
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Utilisateur utilisateur;
    private final AlerteJmsConsumer ecouteAlertes = new AlerteJmsConsumer();
    private final Timer minuteur;
    private boolean chargementEnCours;

    private final JLabel nbPatients = chiffre(Style.BLEU);
    private final JLabel nbMedecins = chiffre(Style.BLEU);
    private final JLabel nbRendezVous = chiffre(Style.BLEU);
    private final JLabel nbChambres = chiffre(Style.BLEU);
    private final JLabel nbCritiques = chiffre(Style.ROUGE);
    private final JLabel nbAlertes = chiffre(Style.ROUGE);
    private final JLabel lblStatut = new JLabel("Chargement des données…");

    private final DefaultTableModel modeleSurveilles = modele("Patient", "Service", "Temp. (°C)", "FC (bpm)", "État");
    private final DefaultTableModel modeleAlertes =
            modele("Date / Heure", "Patient", "Temp. (°C)", "FC (bpm)", "Message");
    private final JTable tableSurveilles = new JTable(modeleSurveilles);
    private final JTable tableAlertes = new JTable(modeleAlertes);
    private List<PatientSurveille> lignesSurveillees = new ArrayList<>();

    public InterfaceSystemeHopital() {
        this(null);
    }

    public InterfaceSystemeHopital(Utilisateur utilisateur) {
        this.utilisateur = utilisateur;
        setTitle("Smart Hospital — Espace Administrateur");
        setSize(1280, 740);
        setMinimumSize(new Dimension(1020, 620));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        construireInterface();

        minuteur = new Timer(PERIODE_ACTUALISATION_MS, e -> actualiser());
        minuteur.start();
        // Une nouvelle alerte rafraîchit l'écran tout de suite (sans rien afficher de technique).
        Thread ecoute = new Thread(() ->
                ecouteAlertes.demarrerEcoute(message -> SwingUtilities.invokeLater(this::actualiser)),
                "Ecoute-Alertes");
        ecoute.setDaemon(true);
        ecoute.start();
        actualiser();
    }

    // ------------------------------------------------------------------ construction

    private static JLabel chiffre(Color couleur) {
        JLabel l = new JLabel("—", SwingConstants.CENTER);
        l.setFont(Style.police(Font.BOLD, 30));
        l.setForeground(couleur);
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        return l;
    }

    private static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private void construireInterface() {
        JPanel racine = new JPanel(new BorderLayout(12, 12));
        racine.setBackground(Style.FOND);
        racine.setBorder(new EmptyBorder(14, 16, 12, 16));
        setContentPane(racine);

        racine.add(construireEntete(), BorderLayout.NORTH);

        JPanel centre = new JPanel(new BorderLayout(0, 12));
        centre.setOpaque(false);
        JPanel cartes = new JPanel(new GridLayout(1, 6, 10, 0));
        cartes.setOpaque(false);
        cartes.add(carteChiffre(nbPatients, "Patients"));
        cartes.add(carteChiffre(nbMedecins, "Médecins"));
        cartes.add(carteChiffre(nbRendezVous, "Rendez-vous"));
        cartes.add(carteChiffre(nbChambres, "Chambres libres"));
        cartes.add(carteChiffre(nbCritiques, "Patients critiques"));
        cartes.add(carteChiffre(nbAlertes, "Alertes (récentes)"));
        cartes.setPreferredSize(new Dimension(800, 84));
        centre.add(cartes, BorderLayout.NORTH);

        JPanel tableaux = new JPanel(new GridBagLayout());
        tableaux.setOpaque(false);
        GridBagConstraints gauche = new GridBagConstraints();
        gauche.gridx = 0;
        gauche.weightx = 0.35;
        gauche.weighty = 1;
        gauche.fill = GridBagConstraints.BOTH;
        gauche.insets = new Insets(0, 0, 0, 6);
        tableaux.add(construirePanneauSurveilles(), gauche);
        GridBagConstraints droite = new GridBagConstraints();
        droite.gridx = 1;
        droite.weightx = 0.65;
        droite.weighty = 1;
        droite.fill = GridBagConstraints.BOTH;
        droite.insets = new Insets(0, 6, 0, 0);
        tableaux.add(construirePanneauAlertes(), droite);
        centre.add(tableaux, BorderLayout.CENTER);
        racine.add(centre, BorderLayout.CENTER);

        lblStatut.setFont(Style.police(Font.PLAIN, 11));
        lblStatut.setForeground(Style.BLEU);
        lblStatut.setBorder(new EmptyBorder(0, 4, 0, 4));
        racine.add(lblStatut, BorderLayout.SOUTH);
    }

    private JPanel construireEntete() {
        JPanel entete = new JPanel(new BorderLayout(10, 4));
        entete.setBackground(Style.BLANC);
        entete.setBorder(Style.carte(10));

        JPanel titres = new JPanel();
        titres.setOpaque(false);
        titres.setLayout(new BoxLayout(titres, BoxLayout.Y_AXIS));
        titres.add(Style.titre("ESPACE ADMINISTRATEUR — TABLEAU DE BORD DE L'HÔPITAL", Style.BLEU_FONCE, 17));
        titres.add(Box.createVerticalStrut(3));
        String qui = utilisateur == null ? "" : "Connecté : " + utilisateur.nomComplet() + " — ";
        JLabel sousTitre = new JLabel(qui + "les informations se mettent à jour automatiquement.");
        sousTitre.setFont(Style.police(Font.PLAIN, 12));
        sousTitre.setForeground(Style.BLEU);
        titres.add(sousTitre);
        entete.add(titres, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton medecin = Style.bouton("Espace Médecin", Style.BLEU_FONCE, Color.WHITE);
        medecin.addActionListener(e ->
                SwingUtilities.invokeLater(() -> new InterfaceMedecin(utilisateur, true).setVisible(true)));
        JButton patient = Style.bouton("Espace Patient", Style.BLEU, Color.WHITE);
        patient.addActionListener(e ->
                SwingUtilities.invokeLater(() -> new InterfacePatient(utilisateur).setVisible(true)));
        JButton actualiser = Style.bouton("Actualiser", Style.VERT_SAUGE, new Color(0x16, 0x3B, 0x2E));
        actualiser.addActionListener(e -> actualiser());
        JButton retour = Style.bouton("← Retour à la connexion", new Color(0x6F, 0x8F, 0xA3), Color.WHITE);
        retour.addActionListener(e -> dispose());
        actions.add(medecin);
        actions.add(patient);
        actions.add(actualiser);
        actions.add(retour);
        entete.add(actions, BorderLayout.EAST);
        return entete;
    }

    private JPanel carteChiffre(JLabel valeur, String libelle) {
        JPanel carte = new JPanel();
        carte.setLayout(new BoxLayout(carte, BoxLayout.Y_AXIS));
        carte.setBackground(Style.BLANC);
        carte.setBorder(Style.carte(8));
        JLabel texte = new JLabel(libelle, SwingConstants.CENTER);
        texte.setFont(Style.police(Font.BOLD, 12));
        texte.setForeground(new Color(0x4A, 0x5D, 0x6B));
        texte.setAlignmentX(Component.CENTER_ALIGNMENT);
        carte.add(Box.createVerticalGlue());
        carte.add(valeur);
        carte.add(texte);
        carte.add(Box.createVerticalGlue());
        return carte;
    }

    private JPanel construirePanneauSurveilles() {
        JPanel panneau = new JPanel(new BorderLayout(6, 8));
        panneau.setBackground(Style.BLANC);
        panneau.setBorder(Style.carte(10));
        panneau.add(Style.titre("Patients à surveiller (critique ou attention)", Style.BLEU_FONCE, 13),
                BorderLayout.NORTH);

        Style.styliserTable(tableSurveilles);
        int[] largeurs = {140, 105, 62, 58, 70};
        for (int i = 0; i < largeurs.length; i++) {
            tableSurveilles.getColumnModel().getColumn(i).setPreferredWidth(largeurs[i]);
        }
        tableSurveilles.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc,
                                                           int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                setBackground(sel ? t.getSelectionBackground() : Color.WHITE);
                setHorizontalAlignment(col < 2 ? SwingConstants.LEFT : SwingConstants.CENTER);
                setFont(Style.police(Font.PLAIN, 12));
                setForeground(new Color(0x2B, 0x3A, 0x45));
                if (row < lignesSurveillees.size()) {
                    PatientSurveille p = lignesSurveillees.get(row);
                    boolean critique = p.etat() == EtatVital.CRITIQUE;
                    if (col == 2 && hopital.model.SeuilsVitaux.temperatureCritique(p.temperature())) {
                        setForeground(Style.ROUGE);
                        setFont(Style.police(Font.BOLD, 12));
                    }
                    if (col == 3 && hopital.model.SeuilsVitaux.poulsCritique(p.frequenceCardiaque())) {
                        setForeground(Style.ROUGE);
                        setFont(Style.police(Font.BOLD, 12));
                    }
                    if (col == 4) {
                        setFont(Style.police(Font.PLAIN, 12));
                        setForeground(critique ? Style.ROUGE : Style.ORANGE);
                        if (!sel) setBackground(critique ? Style.ROSE_FOND : Style.ORANGE_FOND);
                    }
                }
                return this;
            }
        });
        tableSurveilles.setToolTipText("Double-cliquez sur un patient pour ouvrir sa fiche");
        tableSurveilles.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) ouvrirFiche(tableSurveilles.rowAtPoint(e.getPoint()));
            }
        });
        panneau.add(Style.defilement(tableSurveilles), BorderLayout.CENTER);
        return panneau;
    }

    private JPanel construirePanneauAlertes() {
        JPanel panneau = new JPanel(new BorderLayout(6, 8));
        panneau.setBackground(Style.CREME);
        panneau.setBorder(Style.carte(10));
        panneau.add(Style.titre("Dernières alertes (toutes, plus récentes en haut)", Style.ROUGE, 13),
                BorderLayout.NORTH);

        Style.styliserTable(tableAlertes);
        int[] largeurs = {142, 112, 72, 64, 250};
        for (int i = 0; i < largeurs.length; i++) {
            tableAlertes.getColumnModel().getColumn(i).setPreferredWidth(largeurs[i]);
        }
        tableAlertes.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc,
                                                           int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                setHorizontalAlignment(col == 2 || col == 3 ? SwingConstants.CENTER : SwingConstants.LEFT);
                setForeground(col == 2 || col == 3 ? Style.ROUGE : new Color(0x2B, 0x3A, 0x45));
                setFont(Style.police(col == 2 || col == 3 ? Font.BOLD : Font.PLAIN, 12));
                setToolTipText(v == null ? null : v.toString());
                return this;
            }
        });
        panneau.add(Style.defilement(tableAlertes), BorderLayout.CENTER);
        return panneau;
    }

    // ------------------------------------------------------------------ données

    private void ouvrirFiche(int ligne) {
        if (ligne < 0 || ligne >= lignesSurveillees.size()) return;
        new DialogueDossierPatient(this, lignesSurveillees.get(ligne)).setVisible(true);
    }

    private void actualiser() {
        if (chargementEnCours) return;
        chargementEnCours = true;
        new SwingWorker<TableauDeBord, Void>() {
            @Override
            protected TableauDeBord doInBackground() throws Exception {
                return ServiceHopital.obtenir().getTableauDeBord();
            }

            @Override
            protected void done() {
                chargementEnCours = false;
                try {
                    afficher(get());
                    lblStatut.setForeground(Style.BLEU);
                    lblStatut.setText("Dernière mise à jour : " + LocalDateTime.now().format(HEURE)
                            + "   ·   Double-cliquez sur un patient pour ouvrir sa fiche.");
                } catch (Exception e) {
                    ServiceHopital.oublier();
                    lblStatut.setForeground(Style.ROUGE);
                    lblStatut.setText(ServiceHopital.messageClair(e) + " Nouvelle tentative automatique…");
                }
            }
        }.execute();
    }

    private void afficher(TableauDeBord d) {
        nbPatients.setText(String.valueOf(d.nbPatients()));
        nbMedecins.setText(String.valueOf(d.nbMedecins()));
        nbRendezVous.setText(String.valueOf(d.nbRendezVous()));
        nbChambres.setText(d.chambresLibres() + " / " + d.chambresTotal());
        nbCritiques.setText(String.valueOf(d.nbPatientsCritiques()));
        nbAlertes.setText(String.valueOf(d.nbAlertesRecentes()));

        Integer patientSelectionne = null;
        int ligneChoisie = tableSurveilles.getSelectedRow();
        if (ligneChoisie >= 0 && ligneChoisie < lignesSurveillees.size()) {
            patientSelectionne = lignesSurveillees.get(ligneChoisie).patientId();
        }
        lignesSurveillees = new ArrayList<>(d.patientsASurveiller());
        modeleSurveilles.setRowCount(0);
        for (PatientSurveille p : lignesSurveillees) {
            modeleSurveilles.addRow(new Object[]{p.nom(), p.service(),
                    String.format(Locale.FRANCE, "%.1f", p.temperature()),
                    p.frequenceCardiaque(), p.etat().libelle()});
        }
        if (patientSelectionne != null) {
            for (int i = 0; i < lignesSurveillees.size(); i++) {
                if (lignesSurveillees.get(i).patientId() == patientSelectionne) {
                    tableSurveilles.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }

        modeleAlertes.setRowCount(0);
        for (Alerte a : d.dernieresAlertes()) {
            modeleAlertes.addRow(new Object[]{
                    a.getDateAlerte().format(DATE_HEURE),
                    a.getNomPatient(),
                    a.getTemperature() == null ? "-" : String.format(Locale.FRANCE, "%.1f", a.getTemperature()),
                    a.getFrequenceCardiaque() == null ? "-" : a.getFrequenceCardiaque(),
                    a.messageLisible()});
        }
    }

    @Override
    public void dispose() {
        if (minuteur != null) minuteur.stop();
        ecouteAlertes.arreter();
        super.dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new InterfaceSystemeHopital().setVisible(true));
    }
}

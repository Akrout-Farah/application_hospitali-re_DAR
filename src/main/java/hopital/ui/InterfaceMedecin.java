package hopital.ui;

import hopital.model.Alerte;
import hopital.model.ChambreOperation;
import hopital.model.Medecin;
import hopital.model.Mesure;
import hopital.model.Patient;
import hopital.rmi.HopitalRmiService;

import hopital.model.Utilisateur;
import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import hopital.model.SeuilsVitaux;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import java.util.function.Function;

public class InterfaceMedecin extends JFrame {
    private static final long serialVersionUID = 1L;

    // Palette claire et apaisante (bleu ciel doux, blanc, crème, vert sauge, bleu hôpital)
    private static final Color FOND_CIEL = new Color(0xD8, 0xEE, 0xF6);
    private static final Color CARTE_BLANC = new Color(0xFF, 0xFF, 0xFF);
    private static final Color CARTE_CREME = new Color(0xF8, 0xF2, 0xE8);
    private static final Color VERT_SAUGE = new Color(0x86, 0xC6, 0xB2);
    private static final Color BLEU_HOPITAL = new Color(0x42, 0x85, 0xAC);
    private static final Color BLEU_FONCE = new Color(0x23, 0x52, 0x70);
    private static final Color BORDURE_DOUCE = new Color(0xB9, 0xD7, 0xE6);
    private static final Color ROUGE_BLOQUE = new Color(0xC9, 0x4A, 0x4A);

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private volatile HopitalRmiService rmiService;
    private final Utilisateur utilisateur;
    private final boolean modeAdministrateur;
    private boolean actualisationEnCours;
    private boolean filtrageEnCours;
    private int generationHistorique;
    private SwingWorker<?, ?> chargementPrincipal;

    private JLabel lblFeedback;

    // Onglet Chambres d'opération
    private JTextField txtNomMedecin;
    private JComboBox<Medecin> comboMedecinsResponsables;
    private JTextField txtRechercheChambre;
    private JComboBox<String> comboChambresDispos;
    private JComboBox<String> comboChambresOccupees;
    private List<String> chambresDisponibles = List.of();
    private List<String> chambresOccupees = List.of();
    private DefaultTableModel modelChambres;

    // Onglet Suivi Patients (Mesures & Alertes)
    private JTextField txtRecherchePatient;
    private JComboBox<PatientOption> comboPatientsSuivi;
    private List<PatientOption> patientsSuivi = List.of();
    private DefaultTableModel modelMesures;
    private DefaultTableModel modelAlertes;

    public InterfaceMedecin() {
        this(null, false);
    }

    public InterfaceMedecin(Utilisateur utilisateur) {
        this(utilisateur, false);
    }

    public InterfaceMedecin(Utilisateur utilisateur, boolean modeAdministrateur) {
        this.utilisateur = utilisateur;
        this.modeAdministrateur = modeAdministrateur;
        setTitle(modeAdministrateur
                ? "Smart Hospital — Espace Médecin (supervision Admin)"
                : "Smart Hospital — Espace Médecin (Chambres d'Opération & Suivi)");
        setSize(1120, 680);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        initialiserInterface();
        actualiserTout();
    }

    private HopitalRmiService obtenirServiceRmi() throws Exception {
        if (rmiService == null) {
            rmiService = ServiceHopital.obtenir();
        }
        return rmiService;
    }

    private Border creerBordureRelief() {
        Border ombreDouce = new EmptyBorder(0, 0, 4, 4);
        Border contour = new CompoundBorder(
                new LineBorder(BORDURE_DOUCE, 1, true),
                new EmptyBorder(14, 16, 14, 16)
        );
        return new CompoundBorder(ombreDouce, contour);
    }

    private JButton creerBoutonRelief(String texte, Color couleurFond, Color couleurTexte) {
        JButton btn = new JButton(texte);
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        btn.setBackground(couleurFond);
        btn.setForeground(couleurTexte);
        btn.setFocusPainted(false);
        btn.setBorder(new CompoundBorder(
                new LineBorder(couleurFond.darker(), 1, true),
                new EmptyBorder(8, 14, 8, 14)
        ));
        return btn;
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(FOND_CIEL);
        root.setBorder(new EmptyBorder(14, 16, 14, 16));
        setContentPane(root);

        // En-tête
        JPanel header = new JPanel(new BorderLayout(10, 4));
        header.setBackground(CARTE_BLANC);
        header.setBorder(creerBordureRelief());

        JLabel titre = new JLabel("ESPACE MÉDECIN — BLOC OPÉRATOIRE & SUIVI CLINIQUE");
        titre.setFont(new Font("SansSerif", Font.BOLD, 17));
        titre.setForeground(BLEU_FONCE);

        String qui = modeAdministrateur
                ? "Mode administrateur"
                : (utilisateur == null ? "Médecin" : "Connecté : " + utilisateur.nomComplet());
        JLabel sousTitre = new JLabel(qui + " — réserver une chambre la rend indisponible pour les autres médecins.");
        sousTitre.setFont(new Font("SansSerif", Font.PLAIN, 12));
        sousTitre.setForeground(BLEU_HOPITAL);

        JPanel titres = new JPanel();
        titres.setLayout(new BoxLayout(titres, BoxLayout.Y_AXIS));
        titres.setOpaque(false);
        titres.add(titre);
        titres.add(Box.createVerticalStrut(3));
        titres.add(sousTitre);

        header.add(titres, BorderLayout.WEST);
        JButton btnRetour = creerBoutonRelief(
                "← Retour à la connexion", new Color(0x6F, 0x8F, 0xA3), Color.WHITE);
        btnRetour.addActionListener(e -> dispose());
        JPanel actionsEntete = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionsEntete.setOpaque(false);
        actionsEntete.add(btnRetour);
        header.add(actionsEntete, BorderLayout.EAST);
        getRootPane().getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "retourConnexion");
        getRootPane().getActionMap().put("retourConnexion", new AbstractAction() {
            private static final long serialVersionUID = 1L;
            @Override
            public void actionPerformed(ActionEvent e) {
                dispose();
            }
        });
        root.add(header, BorderLayout.NORTH);

        // Onglets
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("SansSerif", Font.BOLD, 13));
        tabs.addTab("Chambres d'Opération", creerOngletChambres());
        tabs.addTab("Mesures & Alertes Patients", creerOngletPatients());

        root.add(tabs, BorderLayout.CENTER);

        // Barre de statut en bas
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setBackground(CARTE_BLANC);
        footer.setBorder(new CompoundBorder(
                new LineBorder(BORDURE_DOUCE, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        lblFeedback = new JLabel("Prêt.");
        lblFeedback.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblFeedback.setForeground(BLEU_FONCE);
        lblFeedback.setBorder(new EmptyBorder(7, 9, 7, 9));

        JButton btnRefresh = creerBoutonRelief("Actualiser tout", BLEU_HOPITAL, Color.WHITE);
        btnRefresh.addActionListener(e -> actualiserTout());

        footer.add(lblFeedback, BorderLayout.CENTER);
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        boutons.setOpaque(false);
        boutons.add(btnRefresh);
        footer.add(boutons, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);
    }

    private JPanel creerOngletChambres() {
        JPanel panel = new JPanel(new GridLayout(1, 2, 14, 0));
        panel.setBackground(FOND_CIEL);
        panel.setBorder(new EmptyBorder(10, 4, 4, 4));

        // Gauche : Actions réservation / libération
        JPanel carteActions = new JPanel();
        carteActions.setLayout(new BoxLayout(carteActions, BoxLayout.Y_AXIS));
        carteActions.setBackground(CARTE_BLANC);
        carteActions.setBorder(creerBordureRelief());

        JLabel lblTitreActions = new JLabel("Gestion des chambres d'opération");
        lblTitreActions.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblTitreActions.setForeground(BLEU_FONCE);
        lblTitreActions.setAlignmentX(Component.LEFT_ALIGNMENT);

        if (modeAdministrateur) {
            comboMedecinsResponsables = new JComboBox<>();
            comboMedecinsResponsables.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            comboMedecinsResponsables.setAlignmentX(Component.LEFT_ALIGNMENT);
            comboMedecinsResponsables.setBackground(CARTE_CREME);
            comboMedecinsResponsables.setMaximumRowCount(12);
        } else {
            txtNomMedecin = new JTextField(utilisateur == null ? "Médecin" : utilisateur.nomComplet());
            txtNomMedecin.setEditable(false);
            txtNomMedecin.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            txtNomMedecin.setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        txtRechercheChambre = creerChampRecherche("Saisir un numéro ou un bloc...");
        txtRechercheChambre.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        txtRechercheChambre.setAlignmentX(Component.LEFT_ALIGNMENT);
        ajouterEcouteurRecherche(txtRechercheChambre, this::appliquerFiltreChambres);

        comboChambresDispos = new JComboBox<>();
        comboChambresDispos.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        comboChambresDispos.setAlignmentX(Component.LEFT_ALIGNMENT);
        comboChambresDispos.setBackground(CARTE_CREME);
        comboChambresDispos.setMaximumRowCount(12);

        JButton btnReserver = creerBoutonRelief("Réserver (Bloquer pour les autres)", VERT_SAUGE, new Color(0x16, 0x3B, 0x2E));
        btnReserver.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnReserver.addActionListener(e -> reserverChambreSelectionnee());

        comboChambresOccupees = new JComboBox<>();
        comboChambresOccupees.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        comboChambresOccupees.setAlignmentX(Component.LEFT_ALIGNMENT);
        comboChambresOccupees.setBackground(CARTE_CREME);
        comboChambresOccupees.setMaximumRowCount(12);

        JButton btnLiberer = creerBoutonRelief("Libérer la chambre", BLEU_HOPITAL, Color.WHITE);
        btnLiberer.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnLiberer.addActionListener(e -> libererChambreSelectionnee());

        carteActions.add(lblTitreActions);
        carteActions.add(Box.createVerticalStrut(12));
        carteActions.add(creerLabel(modeAdministrateur
                ? "Médecin responsable de la réservation :" : "Médecin demandeur :"));
        carteActions.add(modeAdministrateur ? comboMedecinsResponsables : txtNomMedecin);
        carteActions.add(Box.createVerticalStrut(10));
        carteActions.add(creerLabel("Rechercher une chambre :"));
        carteActions.add(txtRechercheChambre);
        carteActions.add(Box.createVerticalStrut(10));
        carteActions.add(creerLabel("Chambres disponibles :"));
        carteActions.add(comboChambresDispos);
        carteActions.add(Box.createVerticalStrut(8));
        carteActions.add(btnReserver);
        carteActions.add(Box.createVerticalStrut(18));
        carteActions.add(creerLabel("Chambres actuellement réservées :"));
        carteActions.add(comboChambresOccupees);
        carteActions.add(Box.createVerticalStrut(8));
        carteActions.add(btnLiberer);

        // Droite : Tableau des chambres
        JPanel carteTableau = new JPanel(new BorderLayout(8, 8));
        carteTableau.setBackground(CARTE_CREME);
        carteTableau.setBorder(creerBordureRelief());

        JLabel lblTitreTab = new JLabel("État global des chambres d'opération");
        lblTitreTab.setFont(new Font("SansSerif", Font.BOLD, 15));
        lblTitreTab.setForeground(BLEU_FONCE);

        modelChambres = new DefaultTableModel(new Object[]{"Code Chambre", "Statut", "Réservée par"}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        JTable tableChambres = new JTable(modelChambres);
        tableChambres.setRowHeight(26);
        tableChambres.getTableHeader().setBackground(FOND_CIEL);
        tableChambres.setBackground(CARTE_BLANC);

        carteTableau.add(lblTitreTab, BorderLayout.NORTH);
        carteTableau.add(new JScrollPane(tableChambres), BorderLayout.CENTER);

        panel.add(carteActions);
        panel.add(carteTableau);
        return panel;
    }

    private JPanel creerOngletPatients() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(FOND_CIEL);
        panel.setBorder(new EmptyBorder(10, 4, 4, 4));

        JPanel barreHaut = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        barreHaut.setBackground(CARTE_BLANC);
        barreHaut.setBorder(new CompoundBorder(
                new LineBorder(BORDURE_DOUCE, 1, true),
                new EmptyBorder(6, 10, 6, 10)
        ));

        JLabel lblP = new JLabel("Rechercher un patient :");
        lblP.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblP.setForeground(BLEU_FONCE);

        comboPatientsSuivi = new JComboBox<>();
        comboPatientsSuivi.setPreferredSize(new Dimension(240, 28));
        comboPatientsSuivi.setMaximumRowCount(12);
        comboPatientsSuivi.addActionListener(e -> {
            if (!actualisationEnCours && !filtrageEnCours) chargerMesuresEtAlertesPatient();
        });
        txtRecherchePatient = creerChampRecherche("Saisir un nom ou un numéro...");
        txtRecherchePatient.setPreferredSize(new Dimension(210, 28));
        ajouterEcouteurRecherche(txtRecherchePatient, this::appliquerFiltrePatients);

        JButton btnCharger = creerBoutonRelief("Charger historique", BLEU_HOPITAL, Color.WHITE);
        btnCharger.addActionListener(e -> chargerMesuresEtAlertesPatient());

        barreHaut.add(lblP);
        barreHaut.add(txtRecherchePatient);
        barreHaut.add(comboPatientsSuivi);
        barreHaut.add(btnCharger);

        JPanel grilles = new JPanel(new GridLayout(1, 2, 12, 0));
        grilles.setOpaque(false);

        JPanel blocMesures = new JPanel(new BorderLayout(6, 6));
        blocMesures.setBackground(CARTE_BLANC);
        blocMesures.setBorder(creerBordureRelief());
        JLabel lblM = new JLabel("Mesures vitales (température et pouls)");
        lblM.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblM.setForeground(BLEU_FONCE);
        modelMesures = new DefaultTableModel(new Object[]{"Température (°C)", "Pouls (bpm)", "Date / Heure"}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tableMesures = new JTable(modelMesures);
        Style.styliserTable(tableMesures);
        tableMesures.setDefaultRenderer(Object.class, new RenduConstantes());
        blocMesures.add(lblM, BorderLayout.NORTH);
        blocMesures.add(Style.defilement(tableMesures), BorderLayout.CENTER);

        JPanel blocAlertes = new JPanel(new BorderLayout(6, 6));
        blocAlertes.setBackground(CARTE_CREME);
        blocAlertes.setBorder(creerBordureRelief());
        JLabel lblA = new JLabel("Alertes critiques du patient");
        lblA.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblA.setForeground(ROUGE_BLOQUE);
        modelAlertes = new DefaultTableModel(
                new Object[]{"Date / Heure", "Temp. (°C)", "Pouls (bpm)", "Message d'alerte"}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable tableAlertes = new JTable(modelAlertes);
        Style.styliserTable(tableAlertes);
        tableAlertes.setDefaultRenderer(Object.class, new RenduConstantes());
        tableAlertes.getColumnModel().getColumn(0).setPreferredWidth(135);
        tableAlertes.getColumnModel().getColumn(1).setPreferredWidth(75);
        tableAlertes.getColumnModel().getColumn(2).setPreferredWidth(85);
        tableAlertes.getColumnModel().getColumn(3).setPreferredWidth(230);
        blocAlertes.add(lblA, BorderLayout.NORTH);
        blocAlertes.add(Style.defilement(tableAlertes), BorderLayout.CENTER);

        grilles.add(blocMesures);
        grilles.add(blocAlertes);

        panel.add(barreHaut, BorderLayout.NORTH);
        panel.add(grilles, BorderLayout.CENTER);
        return panel;
    }

    private JTextField creerChampRecherche(String texteIndicatif) {
        JTextField champ = new JTextField();
        champ.setToolTipText(texteIndicatif);
        champ.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        return champ;
    }

    private void ajouterEcouteurRecherche(JTextField champ, Runnable action) {
        champ.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                action.run();
            }
        });
    }

    private void appliquerFiltrePatients() {
        if (comboPatientsSuivi == null) return;
        Integer ancienId = idPatientSelectionne();
        boolean ancienneActualisation = actualisationEnCours;
        boolean ancienFiltrage = filtrageEnCours;
        filtrageEnCours = true;
        actualisationEnCours = true;
        try {
            filtrerCombo(comboPatientsSuivi, patientsSuivi, txtRecherchePatient.getText(),
                    PatientOption::toString);
        } finally {
            actualisationEnCours = ancienneActualisation;
            filtrageEnCours = ancienFiltrage;
        }

        Integer nouvelId = idPatientSelectionne();
        if (nouvelId == null) {
            modelMesures.setRowCount(0);
            modelAlertes.setRowCount(0);
            afficherBanniere(patientsSuivi.isEmpty()
                    ? "Aucun patient enregistré pour le moment."
                    : "Aucun patient ne correspond à « "
                            + txtRecherchePatient.getText().trim() + " ».", true);
        } else if (!java.util.Objects.equals(ancienId, nouvelId)) {
            chargerMesuresEtAlertesPatient();
        } else if (lblFeedback.getText().startsWith("Aucun patient ne correspond")) {
            afficherBanniere("Prêt.", false);
        }
    }

    private <T> void filtrerCombo(JComboBox<T> combo, List<T> valeurs, String recherche,
                                  Function<T, String> libelle) {
        String selectionPrecedente = combo.getSelectedItem() == null
                ? null : combo.getSelectedItem().toString();
        String terme = rechercheNormalisee(recherche);
        combo.removeAllItems();
        T selectionConservee = null;
        for (T valeur : valeurs) {
            if (terme.isEmpty() || rechercheNormalisee(libelle.apply(valeur)).contains(terme)) {
                combo.addItem(valeur);
                if (selectionPrecedente != null
                        && selectionPrecedente.equals(valeur.toString())) {
                    selectionConservee = valeur;
                }
            }
        }
        if (selectionConservee != null) combo.setSelectedItem(selectionConservee);
    }

    private String rechercheNormalisee(String texte) {
        return Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    private Integer idPatientSelectionne() {
        Object selection = comboPatientsSuivi == null ? null : comboPatientsSuivi.getSelectedItem();
        return selection instanceof PatientOption ? ((PatientOption) selection).id : null;
    }

    private JLabel creerLabel(String texte) {
        JLabel lbl = new JLabel(texte);
        lbl.setFont(new Font("SansSerif", Font.BOLD, 12));
        lbl.setForeground(BLEU_FONCE);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    private void reserverChambreSelectionnee() {
        String code = (String) comboChambresDispos.getSelectedItem();

        if (code == null || code.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Sélectionne une chambre disponible.",
                    "Chambres", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String medecin;
        if (modeAdministrateur) {
            Medecin medecinSelectionne = (Medecin) comboMedecinsResponsables.getSelectedItem();
            if (medecinSelectionne == null) {
                JOptionPane.showMessageDialog(this,
                        "Aucun médecin disponible. Ajoute un compte médecin puis actualise.",
                        "Médecin responsable", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            medecin = medecinSelectionne.nomComplet().trim();
        } else {
            medecin = utilisateur == null
                    ? txtNomMedecin.getText().trim() : utilisateur.nomComplet().trim();
        }
        executerActionRmi(() -> obtenirServiceRmi().reserverChambre(code, medecin), ok -> {
            if (ok) {
                afficherBanniere("Chambre [" + code + "] réservée par " + medecin + ".", false);
                effacerRechercheChambres();
            } else {
                afficherBanniere("Chambre [" + code + "] déjà réservée par un autre médecin.", true);
                JOptionPane.showMessageDialog(this, "La chambre " + code + " n'est plus disponible.",
                        "Chambre indisponible", JOptionPane.ERROR_MESSAGE);
            }
            actualiserTout();
        });
    }

    private void libererChambreSelectionnee() {
        String code = (String) comboChambresOccupees.getSelectedItem();
        if (code == null || code.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Sélectionne une chambre réservée.",
                    "Chambres", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        executerActionRmi(() -> obtenirServiceRmi().libererChambre(code), ok -> {
            if (ok) {
                afficherBanniere("Chambre [" + code + "] libérée et de nouveau disponible.", false);
                effacerRechercheChambres();
            } else {
                afficherBanniere("Impossible de libérer [" + code + "].", true);
            }
            actualiserTout();
        });
    }

    private void effacerRechercheChambres() {
        txtRechercheChambre.setText("");
    }

    private void appliquerFiltreChambres() {
        if (comboChambresDispos == null || comboChambresOccupees == null) return;
        filtrageEnCours = true;
        try {
            rafraichirComboChambres(comboChambresDispos, chambresDisponibles);
            rafraichirComboChambres(comboChambresOccupees, chambresOccupees);
        } finally {
            filtrageEnCours = false;
        }
    }

    private void chargerMesuresEtAlertesPatient() {
        PatientOption sel = (PatientOption) comboPatientsSuivi.getSelectedItem();
        if (sel == null) {
            modelMesures.setRowCount(0);
            modelAlertes.setRowCount(0);
            if (!actualisationEnCours) {
                afficherBanniere(patientsSuivi.isEmpty()
                        ? "Aucun patient enregistré pour le moment."
                        : "Aucun patient ne correspond à « "
                                + txtRecherchePatient.getText().trim() + " ».", true);
            }
            return;
        }

        int generation = ++generationHistorique;
        int patientId = sel.id;
        afficherBanniere("Chargement de l'historique du patient…", false);
        new SwingWorker<HistoriqueDonnees, Void>() {
            @Override
            protected HistoriqueDonnees doInBackground() throws Exception {
                HopitalRmiService service = obtenirServiceRmi();
                return new HistoriqueDonnees(
                        service.getMesures(patientId), service.getAlertesParPatient(patientId));
            }

            @Override
            protected void done() {
                if (generation != generationHistorique) return;
                try {
                    HistoriqueDonnees historique = get();
                    afficherHistorique(historique.mesures(), historique.alertes());
                    afficherEtatHistorique(historique.mesures(), historique.alertes());
                } catch (Exception e) {
                    rmiService = null;
                    ServiceHopital.oublier();
                    afficherEchec(e);
                }
            }
        }.execute();
    }

    private void actualiserTout() {
        if (chargementPrincipal != null && !chargementPrincipal.isDone()) return;
        generationHistorique++;
        Object selection = comboPatientsSuivi == null ? null : comboPatientsSuivi.getSelectedItem();
        Integer patientId = selection instanceof PatientOption ? ((PatientOption) selection).id : null;
        afficherBanniere("Chargement des données…", false);
        chargementPrincipal = new SwingWorker<SnapshotDonnees, Void>() {
            @Override
            protected SnapshotDonnees doInBackground() throws Exception {
                HopitalRmiService service = obtenirServiceRmi();
                List<ChambreOperation> chambres = service.getToutesLesChambres();
                List<Patient> patients = service.getPatients();
                List<Medecin> medecins = modeAdministrateur ? service.getMedecins() : List.of();
                Patient patientSelectionne = null;
                if (patientId != null) {
                    for (Patient patient : patients) {
                        if (patient.getId() == patientId) {
                            patientSelectionne = patient;
                            break;
                        }
                    }
                }
                if (patientSelectionne == null && !patients.isEmpty()) {
                    patientSelectionne = patients.get(0);
                }
                List<Mesure> mesures = patientSelectionne == null
                        ? List.of() : service.getMesures(patientSelectionne.getId());
                List<Alerte> alertes = patientSelectionne == null
                        ? List.of() : service.getAlertesParPatient(patientSelectionne.getId());
                return new SnapshotDonnees(chambres, patients, medecins,
                        patientSelectionne, mesures, alertes);
            }

            @Override
            protected void done() {
                try {
                    SnapshotDonnees donnees = get();
                    actualisationEnCours = true;
                    try {
                        remplirChambres(donnees.chambres());
                        if (modeAdministrateur) {
                            remplirMedecinsResponsables(donnees.medecins());
                        }
                        patientsSuivi = donnees.patients().stream()
                                .map(patient -> new PatientOption(patient.getId(), patient.getNom()))
                                .toList();
                        filtrerCombo(comboPatientsSuivi, patientsSuivi, txtRecherchePatient.getText(),
                                PatientOption::toString);
                    } finally {
                        actualisationEnCours = false;
                    }
                    generationHistorique++;
                    afficherEtatBase(donnees);
                    if (java.util.Objects.equals(idPatientSelectionne(),
                            donnees.patientSelectionne() == null
                                    ? null : donnees.patientSelectionne().getId())) {
                        afficherHistorique(donnees.mesures(), donnees.alertes());
                    } else if (idPatientSelectionne() != null) {
                        chargerMesuresEtAlertesPatient();
                    } else {
                        modelMesures.setRowCount(0);
                        modelAlertes.setRowCount(0);
                        afficherBanniere(patientsSuivi.isEmpty()
                                ? "Aucun patient enregistré pour le moment."
                                : "Aucun patient ne correspond à « "
                                        + txtRecherchePatient.getText().trim() + " ».", true);
                    }
                } catch (Exception e) {
                    rmiService = null;
                    ServiceHopital.oublier();
                    chambresDisponibles = List.of();
                    chambresOccupees = List.of();
                    patientsSuivi = List.of();
                    rafraichirComboChambres(comboChambresDispos, chambresDisponibles);
                    rafraichirComboChambres(comboChambresOccupees, chambresOccupees);
                    comboPatientsSuivi.removeAllItems();
                    modelChambres.setRowCount(0);
                    modelMesures.setRowCount(0);
                    modelAlertes.setRowCount(0);
                    afficherEchec(e);
                }
            }
        };
        chargementPrincipal.execute();
    }

    private void remplirMedecinsResponsables(List<Medecin> medecins) {
        Medecin selectionPrecedente = (Medecin) comboMedecinsResponsables.getSelectedItem();
        comboMedecinsResponsables.removeAllItems();
        for (Medecin medecin : medecins) {
            comboMedecinsResponsables.addItem(medecin);
            if (medecin.equals(selectionPrecedente)) {
                comboMedecinsResponsables.setSelectedItem(medecin);
            }
        }
    }

    private void remplirChambres(List<ChambreOperation> chambres) {
        chambresDisponibles = chambres.stream().filter(ChambreOperation::isDisponible)
                .map(ChambreOperation::getCodeChambre).toList();
        chambresOccupees = chambres.stream().filter(chambre -> !chambre.isDisponible())
                .map(ChambreOperation::getCodeChambre).toList();
        modelChambres.setRowCount(0);
        for (ChambreOperation chambre : chambres) {
            boolean disponible = chambre.isDisponible();
            String statut = disponible ? "✔ Disponible" : "🔒 Indisponible (Bloquée)";
            String medecin = disponible ? "-" : (chambre.getReserveePar() == null
                    ? "Occupée" : chambre.getReserveePar());
            modelChambres.addRow(new Object[]{chambre.getCodeChambre(), statut, medecin});
        }
        appliquerFiltreChambres();
    }

    private void rafraichirComboChambres(JComboBox<String> combo, List<String> chambres) {
        String selectionPrecedente = (String) combo.getSelectedItem();
        String terme = rechercheNormalisee(txtRechercheChambre.getText());
        combo.removeAllItems();
        for (String chambre : chambres) {
            if (terme.isEmpty() || rechercheNormalisee(chambre).contains(terme)) {
                combo.addItem(chambre);
                if (chambre.equals(selectionPrecedente)) {
                    combo.setSelectedItem(chambre);
                }
            }
        }
    }

    private void afficherHistorique(List<Mesure> mesures, List<Alerte> alertes) {
        modelMesures.setRowCount(0);
        for (Mesure mesure : mesures) {
            modelMesures.addRow(new Object[]{mesure.getTemperature(), mesure.getFrequenceCardiaque(),
                    mesure.getDateMesure().format(FORMAT_DATE)});
        }
        modelAlertes.setRowCount(0);
        for (Alerte alerte : alertes) {
            modelAlertes.addRow(new Object[]{alerte.getDateAlerte().format(FORMAT_DATE),
                    alerte.getTemperature() == null ? "-" : alerte.getTemperature(),
                    alerte.getFrequenceCardiaque() == null ? "-" : alerte.getFrequenceCardiaque(),
                    alerte.messageLisible()});
        }
    }

    private void afficherEtatBase(SnapshotDonnees donnees) {
        if (donnees.patients().isEmpty()) {
            afficherBanniere("Aucun patient enregistré pour le moment.", true);
        } else if (donnees.chambres().isEmpty()) {
            afficherBanniere("Aucune salle d'opération enregistrée pour le moment.", true);
        } else if (donnees.chambres().stream().noneMatch(ChambreOperation::isDisponible)) {
            afficherBanniere("Toutes les chambres sont actuellement réservées.", false);
        } else {
            afficherBanniere("Données actualisées.", false);
        }
    }

    private void afficherEtatHistorique(List<Mesure> mesures, List<Alerte> alertes) {
        if (mesures.isEmpty() && alertes.isEmpty()) {
            afficherBanniere("Aucune mesure enregistrée pour ce patient pour le moment.", false);
        } else if (alertes.isEmpty()) {
            afficherBanniere("Aucune alerte pour ce patient (alerte si la température dépasse "
                    + SeuilsVitaux.TEMP_CRITIQUE + " °C ou si le pouls dépasse " + SeuilsVitaux.FC_CRITIQUE + " bpm).", false);
        } else {
            afficherBanniere("Historique actualisé.", false);
        }
    }

    private void executerActionRmi(Callable<Boolean> action, Consumer<Boolean> succes) {
        afficherBanniere("Opération en cours…", false);
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return action.call();
            }

            @Override
            protected void done() {
                try {
                    succes.accept(get());
                } catch (Exception e) {
                    rmiService = null;
                    ServiceHopital.oublier();
                    afficherEchec(e);
                }
            }
        }.execute();
    }

    private void afficherEchec(Exception erreur) {
        afficherBanniere(ServiceHopital.messageClair(erreur), true);
    }

    private void afficherBanniere(String texte, boolean erreur) {
        lblFeedback.setText(texte);
        lblFeedback.setForeground(erreur ? ROUGE_BLOQUE : BLEU_FONCE);
        lblFeedback.setOpaque(erreur);
        if (erreur) lblFeedback.setBackground(new Color(0xFD, 0xE8, 0xE8));
    }

    /** Met en couleur les valeurs hors normes : orange = à surveiller, rouge = critique. */
    private static final class RenduConstantes extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selection,
                                                       boolean focus, int ligne, int colonne) {
            super.getTableCellRendererComponent(table, valeur, selection, focus, ligne, colonne);
            setHorizontalAlignment(valeur instanceof Number || "-".equals(valeur)
                    ? SwingConstants.CENTER : SwingConstants.LEFT);
            setForeground(new Color(0x2B, 0x3A, 0x45));
            setFont(Style.police(Font.PLAIN, 12));
            Color couleur = null;
            String nomColonne = table.getColumnName(colonne);
            if (valeur instanceof Double && nomColonne.startsWith("Temp")) {
                double t = (Double) valeur;
                if (SeuilsVitaux.temperatureCritique(t)) couleur = Style.ROUGE;
                else if (t >= SeuilsVitaux.TEMP_ATTENTION) couleur = Style.ORANGE;
            } else if (valeur instanceof Integer && nomColonne.startsWith("Pouls")) {
                int fc = (Integer) valeur;
                if (SeuilsVitaux.poulsCritique(fc)) couleur = Style.ROUGE;
                else if (fc >= SeuilsVitaux.FC_ATTENTION) couleur = Style.ORANGE;
            }
            if (couleur != null) {
                setForeground(couleur);
                setFont(Style.police(Font.BOLD, 12));
            }
            return this;
        }
    }

    private record SnapshotDonnees(List<ChambreOperation> chambres, List<Patient> patients,
                                   List<Medecin> medecins,
                                   Patient patientSelectionne, List<Mesure> mesures, List<Alerte> alertes) {
    }

    private record HistoriqueDonnees(List<Mesure> mesures, List<Alerte> alertes) {
    }

    private static final class PatientOption {
        final int id;
        final String nom;

        PatientOption(int id, String nom) {
            this.id = id;
            this.nom = nom;
        }

        @Override
        public String toString() {
            return "#" + id + " - " + nom;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new InterfaceMedecin().setVisible(true));
    }
}
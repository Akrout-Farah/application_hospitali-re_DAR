package hopital.ui;

import hopital.model.Mesure;
import hopital.model.Medecin;
import hopital.model.Patient;
import hopital.model.RendezVous;
import hopital.model.Utilisateur;
import hopital.rmi.HopitalRmiService;
import hopital.rmi.ServeurRMI;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class InterfacePatient extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Color FOND = new Color(0xD8, 0xEE, 0xF6);
    private static final Color BLEU = new Color(0x42, 0x85, 0xAC);
    private static final Color BLEU_FONCE = new Color(0x23, 0x52, 0x70);
    private static final Color VERT = new Color(0x86, 0xC6, 0xB2);
    private static final Color ROUGE = new Color(0xC9, 0x4A, 0x4A);
    private static final Color BORDURE = new Color(0xB9, 0xD7, 0xE6);
    private static final DateTimeFormatter FORMAT_CLE =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter FORMAT_AFFICHAGE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final String[] CRENEAUX = {
            "08:30", "09:30", "10:30", "11:30", "14:00", "15:30"
    };
    private final Utilisateur utilisateur;
    private final boolean administrateur;
    private HopitalRmiService rmiService;
    private JComboBox<Patient> comboPatientsAdmin;
    private JComboBox<Medecin> comboMedecins;
    private JTextField editeurMedecin;
    private JTextField champMotif;
    private JLabel lblPatient;
    private JLabel lblServiceChambre;
    private JLabel lblTemperature;
    private JLabel lblPouls;
    private JLabel lblFeedback;
    private JPanel datesPanel;
    private JPanel creneauxPanel;
    private JPanel rendezVousPanel;
    private CourbeTemperatures courbe;
    private LocalDate dateChoisie = LocalDate.now().plusDays(1);
    private String heureChoisie;
    private List<Patient> patients = new ArrayList<>();
    private List<RendezVous> rendezVous = new ArrayList<>();
    private List<Medecin> medecinsDisponibles = new ArrayList<>();
    private Patient patientCourant;
    private boolean chargementPatients;
    private boolean filtrageMedecinsEnCours;

    public InterfacePatient(Utilisateur utilisateur) {
        this.utilisateur = utilisateur;
        this.administrateur = utilisateur == null || "ADMIN".equals(utilisateur.role());
        setTitle("Smart Hospital — Espace Patient");
        setSize(1100, 850);
        setMinimumSize(new Dimension(900, 680));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        connecterRmi();
        initialiserInterface();
        actualiserDonnees();
    }

    public InterfacePatient() {
        this(null);
    }

    private void connecterRmi() {
        try {
            Registry registry = LocateRegistry.getRegistry("localhost", ServeurRMI.PORT_RMI);
            rmiService = (HopitalRmiService) registry.lookup(ServeurRMI.NOM_SERVICE);
        } catch (Exception e) {
            rmiService = null;
        }
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(FOND);
        root.setBorder(new EmptyBorder(14, 16, 14, 16));
        setContentPane(root);

        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setBackground(Color.WHITE);
        header.setBorder(new EmptyBorder(14, 16, 14, 16));
        JLabel titre = new JLabel("ESPACE PATIENT — MON SUIVI & MES RENDEZ-VOUS");
        titre.setFont(new Font("SansSerif", Font.BOLD, 19));
        titre.setForeground(BLEU_FONCE);
        header.add(titre, BorderLayout.NORTH);

        JPanel enteteDroite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        enteteDroite.setOpaque(false);
        if (administrateur) {
            comboPatientsAdmin = new JComboBox<>();
            comboPatientsAdmin.setPreferredSize(new Dimension(260, 30));
            comboPatientsAdmin.addActionListener(e -> {
                if (!chargementPatients) {
                    Patient selection = (Patient) comboPatientsAdmin.getSelectedItem();
                    if (selection != null) afficherDossier(selection);
                }
            });
            enteteDroite.add(new JLabel("Dossier à consulter :"));
            enteteDroite.add(comboPatientsAdmin);
        } else if (utilisateur != null) {
            enteteDroite.add(new JLabel("Connecté : " + utilisateur.nomComplet()));
        }
        JButton actualiser = creerBouton("Actualiser", BLEU, Color.WHITE);
        actualiser.addActionListener(e -> actualiserDonnees());
        enteteDroite.add(actualiser);
        JButton retour = creerBouton(
                administrateur ? "← Retour" : "← Retour à la connexion",
                new Color(0xE3, 0xEC, 0xF0), BLEU_FONCE);
        retour.addActionListener(e -> dispose());
        enteteDroite.add(retour);
        header.add(enteteDroite, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        JPanel contenu = new JPanel();
        contenu.setOpaque(false);
        contenu.setLayout(new BoxLayout(contenu, BoxLayout.Y_AXIS));
        contenu.setBorder(new EmptyBorder(8, 0, 8, 0));

        JPanel resume = new JPanel(new GridLayout(1, 3, 10, 0));
        resume.setOpaque(false);
        lblPatient = new JLabel("Patient : —");
        lblServiceChambre = new JLabel("Service / chambre : —");
        lblTemperature = new JLabel("Température : — °C");
        lblPouls = new JLabel("Pouls : — bpm");
        resume.add(creerCarteResume("Mon dossier", lblPatient));
        resume.add(creerCarteResume("Service & chambre", lblServiceChambre));
        JPanel constantes = creerCarteResume("Dernières constantes", lblTemperature);
        constantes.add(lblPouls);
        resume.add(constantes);
        contenu.add(resume);
        contenu.add(Box.createVerticalStrut(12));

        JPanel carteCourbe = new JPanel(new BorderLayout(8, 8));
        carteCourbe.setBackground(Color.WHITE);
        carteCourbe.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDURE, 1, true), new EmptyBorder(12, 14, 12, 14)));
        JLabel titreCourbe = new JLabel("Courbe de température — derniers relevés");
        titreCourbe.setFont(new Font("SansSerif", Font.BOLD, 15));
        titreCourbe.setForeground(BLEU_FONCE);
        courbe = new CourbeTemperatures();
        carteCourbe.add(titreCourbe, BorderLayout.NORTH);
        carteCourbe.add(courbe, BorderLayout.CENTER);
        carteCourbe.setPreferredSize(new Dimension(800, 190));
        contenu.add(carteCourbe);
        contenu.add(Box.createVerticalStrut(12));

        JPanel bas = new JPanel(new GridLayout(1, 2, 12, 0));
        bas.setOpaque(false);
        bas.add(creerFormulaireRendezVous());
        bas.add(creerCoffreRendezVous());
        contenu.add(bas);

        JScrollPane scroll = new JScrollPane(contenu);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        root.add(scroll, BorderLayout.CENTER);

        lblFeedback = new JLabel(" ");
        lblFeedback.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblFeedback.setBorder(new EmptyBorder(4, 6, 2, 6));
        root.add(lblFeedback, BorderLayout.SOUTH);
    }

    private JPanel creerCarteResume(String titre, JLabel valeur) {
        JPanel carte = new JPanel();
        carte.setLayout(new BoxLayout(carte, BoxLayout.Y_AXIS));
        carte.setBackground(Color.WHITE);
        carte.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDURE, 1, true), new EmptyBorder(12, 14, 12, 14)));
        JLabel labelTitre = new JLabel(titre);
        labelTitre.setFont(new Font("SansSerif", Font.BOLD, 12));
        labelTitre.setForeground(BLEU);
        valeur.setFont(new Font("SansSerif", Font.BOLD, 16));
        valeur.setForeground(BLEU_FONCE);
        carte.add(labelTitre);
        carte.add(Box.createVerticalStrut(8));
        carte.add(valeur);
        return carte;
    }

    private JPanel creerFormulaireRendezVous() {
        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDURE, 1, true), new EmptyBorder(14, 14, 14, 14)));

        JLabel titre = new JLabel("Mission Rendez-Vous");
        titre.setFont(new Font("SansSerif", Font.BOLD, 17));
        titre.setForeground(BLEU_FONCE);
        form.add(titre);
        form.add(Box.createVerticalStrut(10));

        comboMedecins = new JComboBox<>();
        comboMedecins.setEditable(true);
        editeurMedecin = (JTextField) comboMedecins.getEditor().getEditorComponent();
        editeurMedecin.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                filtrerMedecinsApresSaisie();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                filtrerMedecinsApresSaisie();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                filtrerMedecinsApresSaisie();
            }
        });
        comboMedecins.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        champMotif = new JTextField("Consultation générale");
        champMotif.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        form.add(new JLabel("Médecin"));
        form.add(comboMedecins);
        form.add(Box.createVerticalStrut(8));
        form.add(new JLabel("Motif de consultation"));
        form.add(champMotif);
        form.add(Box.createVerticalStrut(10));

        form.add(new JLabel("Choisis un jour (14 prochains jours)"));
        datesPanel = new JPanel(new GridLayout(0, 7, 4, 4));
        datesPanel.setOpaque(false);
        form.add(datesPanel);
        form.add(Box.createVerticalStrut(10));
        form.add(new JLabel("Créneaux horaires — les créneaux pris sont verrouillés"));
        creneauxPanel = new JPanel(new GridLayout(0, 2, 5, 5));
        creneauxPanel.setOpaque(false);
        form.add(creneauxPanel);
        form.add(Box.createVerticalStrut(10));

        JButton reserver = creerBouton("Valider et verrouiller le rendez-vous", VERT, BLEU_FONCE);
        reserver.setAlignmentX(LEFT_ALIGNMENT);
        reserver.addActionListener(e -> reserverRendezVous());
        form.add(reserver);
        form.add(Box.createVerticalStrut(6));
        afficherCalendrier();
        return form;
    }

    private JPanel creerCoffreRendezVous() {
        JPanel carte = new JPanel(new BorderLayout(8, 8));
        carte.setBackground(Color.WHITE);
        carte.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDURE, 1, true), new EmptyBorder(14, 14, 14, 14)));
        JLabel titre = new JLabel("Coffre des créneaux réservés");
        titre.setFont(new Font("SansSerif", Font.BOLD, 17));
        titre.setForeground(BLEU_FONCE);
        rendezVousPanel = new JPanel();
        rendezVousPanel.setLayout(new BoxLayout(rendezVousPanel, BoxLayout.Y_AXIS));
        rendezVousPanel.setBackground(Color.WHITE);
        JScrollPane scroll = new JScrollPane(rendezVousPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        carte.add(titre, BorderLayout.NORTH);
        carte.add(scroll, BorderLayout.CENTER);
        return carte;
    }

    private void afficherCalendrier() {
        datesPanel.removeAll();
        LocalDate premierJour = LocalDate.now();
        for (int i = 0; i < 14; i++) {
            LocalDate jour = premierJour.plusDays(i);
            String nomJour = jour.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.FRENCH);
            JButton bouton = new JButton("<html><center>" + nomJour + "<br>" + jour.getDayOfMonth()
                    + "/" + jour.getMonthValue() + "</center></html>");
            boolean selectionne = jour.equals(dateChoisie);
            bouton.setBackground(selectionne ? BLEU : new Color(0xF3, 0xF8, 0xFA));
            bouton.setForeground(selectionne ? Color.WHITE : BLEU_FONCE);
            bouton.setFocusPainted(false);
            bouton.addActionListener(e -> {
                dateChoisie = jour;
                heureChoisie = null;
                afficherCalendrier();
                afficherCreneaux();
            });
            datesPanel.add(bouton);
        }
        datesPanel.revalidate();
        datesPanel.repaint();
        afficherCreneaux();
    }

    private void afficherCreneaux() {
        if (creneauxPanel == null) return;
        creneauxPanel.removeAll();
        for (String heure : CRENEAUX) {
            String cle = dateChoisie.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + heure;
            boolean pris = rendezVous.stream().anyMatch(r -> cle.equals(normaliserDateHeure(r.getDateHeure())));
            JButton bouton = new JButton((pris ? "🔒 Pris — " : "Libre — ") + heure);
            bouton.setFocusPainted(false);
            if (pris) {
                bouton.setBackground(new Color(0xFF, 0xE4, 0xE6));
                bouton.setForeground(ROUGE);
                bouton.setEnabled(false);
            } else {
                boolean selectionne = heure.equals(heureChoisie);
                bouton.setBackground(selectionne ? VERT : new Color(0xF3, 0xF8, 0xFA));
                bouton.setForeground(BLEU_FONCE);
                bouton.addActionListener(e -> {
                    heureChoisie = heure;
                    afficherCreneaux();
                });
            }
            creneauxPanel.add(bouton);
        }
        creneauxPanel.revalidate();
        creneauxPanel.repaint();
    }

    private String normaliserDateHeure(String dateHeure) {
        if (dateHeure == null) return "";
        try {
            return LocalDateTime.parse(dateHeure, FORMAT_CLE).format(FORMAT_CLE);
        } catch (RuntimeException e) {
            try {
                return LocalDateTime.parse(dateHeure.replace(' ', 'T')).format(FORMAT_CLE);
            } catch (RuntimeException ignored) {
                return dateHeure;
            }
        }
    }

    private void reserverRendezVous() {
        if (!verifierPatientActif()) return;
        if (rmiService == null) {
            afficherErreur("Serveur RMI non accessible.");
            return;
        }
        if (heureChoisie == null) {
            afficherErreur("Choisis un créneau horaire libre.");
            return;
        }

        String dateHeure = dateChoisie.format(DateTimeFormatter.ISO_LOCAL_DATE) + " " + heureChoisie;
        String motif = champMotif.getText().trim();
        String medecinSaisi = editeurMedecin.getText().trim();
        Medecin medecinChoisi = medecinsDisponibles.stream()
                .filter(option -> option.toString().equalsIgnoreCase(medecinSaisi))
                .findFirst()
                .orElse(null);
        if (medecinChoisi == null) {
            afficherErreur("Sélectionne un médecin dans la liste.");
            return;
        }
        String medecin = medecinChoisi.nomComplet();
        if (motif.isEmpty()) motif = "Consultation";
        try {
            boolean confirmee = rmiService.reserverRendezVous(
                    patientCourant.getId(), dateHeure, medecin, motif);
            if (!confirmee) {
                afficherErreur("Ce créneau vient d'être pris. Choisis-en un autre.");
                actualiserDonnees();
                return;
            }
            heureChoisie = null;
            afficherSucces("Rendez-vous réservé le " + dateChoisie + " à " + medecin + ".");
            actualiserDonnees();
        } catch (Exception e) {
            afficherErreur("Impossible de réserver : " + e.getMessage());
        }
    }

    private boolean verifierPatientActif() {
        if (patientCourant == null) {
            afficherErreur(administrateur
                    ? "Sélectionne un dossier patient."
                    : "Ce compte n'est lié à aucun dossier patient. Crée un nouveau compte et sélectionne un dossier.");
            return false;
        }
        return true;
    }

    private void actualiserDonnees() {
        if (rmiService == null) connecterRmi();
        if (rmiService == null) {
            afficherErreur("Serveur RMI hors ligne. Démarre ServeurRMI.");
            return;
        }

        try {
            patients = rmiService.getPatients();
            rendezVous = rmiService.getRendezVous();
            medecinsDisponibles = rmiService.getMedecins();
            afficherMedecinsFiltres(editeurMedecin.getText(), false);
            if (administrateur) {
                Integer ancienId = patientCourant == null ? null : patientCourant.getId();
                chargementPatients = true;
                comboPatientsAdmin.removeAllItems();
                for (Patient p : patients) comboPatientsAdmin.addItem(p);
                if (ancienId != null) {
                    for (Patient p : patients) {
                        if (p.getId() == ancienId) comboPatientsAdmin.setSelectedItem(p);
                    }
                }
                if (comboPatientsAdmin.getSelectedItem() == null && !patients.isEmpty()) {
                    comboPatientsAdmin.setSelectedIndex(0);
                }
                chargementPatients = false;
                Patient choisi = (Patient) comboPatientsAdmin.getSelectedItem();
                if (choisi != null) afficherDossier(choisi);
            } else if (utilisateur != null && utilisateur.patientId() != null) {
                Patient lie = patients.stream()
                        .filter(p -> p.getId() == utilisateur.patientId())
                        .findFirst().orElse(null);
                afficherDossier(lie);
            } else {
                patientCourant = null;
                afficherDossier(null);
                afficherErreur("Ce compte Patient n'est pas encore associé à un dossier.");
            }
            afficherRendezVous();
            afficherCreneaux();
        } catch (Exception e) {
            afficherErreur("Erreur de chargement des données : " + e.getMessage());
        }
    }

    private void filtrerMedecinsApresSaisie() {
        if (filtrageMedecinsEnCours) return;
        String saisie = editeurMedecin.getText();
        SwingUtilities.invokeLater(() -> afficherMedecinsFiltres(saisie, true));
    }

    private void afficherMedecinsFiltres(String saisie, boolean afficherPopup) {
        if (filtrageMedecinsEnCours) return;
        String recherche = saisie.trim().toLowerCase(Locale.ROOT);
        int positionCurseur = Math.min(editeurMedecin.getCaretPosition(), saisie.length());
        filtrageMedecinsEnCours = true;
        comboMedecins.hidePopup();
        comboMedecins.removeAllItems();
        for (Medecin medecin : medecinsDisponibles) {
            if (recherche.isEmpty() || medecin.toString().toLowerCase(Locale.ROOT).contains(recherche)) {
                comboMedecins.addItem(medecin);
            }
        }
        editeurMedecin.setText(saisie);
        editeurMedecin.setCaretPosition(positionCurseur);
        filtrageMedecinsEnCours = false;
        if (afficherPopup && editeurMedecin.isFocusOwner()
                && !recherche.isEmpty() && comboMedecins.getItemCount() > 0) {
            comboMedecins.showPopup();
        }
    }

    private void afficherDossier(Patient patient) {
        patientCourant = patient;
        if (patient == null) {
            lblPatient.setText("Patient : aucun dossier lié");
            lblServiceChambre.setText("Service / chambre : —");
            lblTemperature.setText("Température : aucun relevé");
            lblPouls.setText("Pouls : aucun relevé");
            courbe.mettreAJour(List.of());
            return;
        }
        lblPatient.setText(patient.getNom() + " (" + patient.getAge() + " ans)");
        lblServiceChambre.setText(patient.getService() + " — " + patient.getChambre());
        try {
            List<Mesure> mesures = rmiService.getMesures(patient.getId());
            mesures.sort(Comparator.comparing(Mesure::getDateMesure).reversed());
            if (mesures.isEmpty()) {
                lblTemperature.setText("Température : aucun relevé");
                lblPouls.setText("Pouls : aucun relevé");
            } else {
                Mesure derniere = mesures.get(0);
                lblTemperature.setText(String.format(Locale.FRANCE, "Température : %.1f °C",
                        derniere.getTemperature()));
                lblPouls.setText("Pouls : " + derniere.getFrequenceCardiaque() + " bpm");
            }
            courbe.mettreAJour(mesures);
        } catch (Exception e) {
            afficherErreur("Impossible de charger les constantes : " + e.getMessage());
        }
        setTitle("Smart Hospital — Espace Patient — " + patient.getNom());
        afficherCreneaux();
    }

    private void afficherRendezVous() {
        rendezVousPanel.removeAll();
        List<RendezVous> rendezVousAffiches = rendezVous;
        if (!administrateur) {
            Integer patientId = utilisateur == null ? null : utilisateur.patientId();
            rendezVousAffiches = patientId == null
                    ? List.of()
                    : rendezVous.stream()
                            .filter(rdv -> rdv.getPatientId() == patientId)
                            .toList();
        }
        if (rendezVousAffiches.isEmpty()) {
            JLabel vide = new JLabel("Aucun rendez-vous réservé pour le moment.");
            vide.setBorder(new EmptyBorder(12, 4, 12, 4));
            rendezVousPanel.add(vide);
        }
        for (RendezVous rdv : rendezVousAffiches) {
            JPanel ligne = new JPanel(new BorderLayout(8, 6));
            ligne.setBackground(new Color(0xF7, 0xFA, 0xFC));
            ligne.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(BORDURE, 1, true), new EmptyBorder(8, 9, 8, 9)));
            String dateAffichee = rdv.getDateHeure();
            try {
                dateAffichee = LocalDateTime.parse(rdv.getDateHeure(), FORMAT_CLE)
                        .format(FORMAT_AFFICHAGE);
            } catch (RuntimeException ignored) {
                // Keep the database value visible if it has an unexpected format.
            }
            JLabel details = new JLabel("<html><b>🔒 " + dateAffichee + "</b><br>"
                    + rdv.getNomPatient() + " — " + rdv.getMedecin() + "<br>"
                    + rdv.getMotif() + "</html>");
            ligne.add(details, BorderLayout.CENTER);
            boolean appartientAuPatient = patientCourant != null
                    && rdv.getPatientId() == patientCourant.getId();
            if (administrateur || appartientAuPatient) {
                JButton annuler = creerBouton("Annuler", new Color(0xFF, 0xE4, 0xE6), ROUGE);
                annuler.addActionListener(e -> annulerRendezVous(rdv));
                ligne.add(annuler, BorderLayout.EAST);
            }
            ligne.setMaximumSize(new Dimension(Integer.MAX_VALUE, 86));
            rendezVousPanel.add(ligne);
            rendezVousPanel.add(Box.createVerticalStrut(6));
        }
        rendezVousPanel.revalidate();
        rendezVousPanel.repaint();
    }

    private void annulerRendezVous(RendezVous rdv) {
        int patientId = administrateur ? rdv.getPatientId() : utilisateur.patientId();
        int choix = JOptionPane.showConfirmDialog(this,
                "Annuler le rendez-vous du " + rdv.getDateHeure() + " ?",
                "Confirmer l'annulation", JOptionPane.YES_NO_OPTION);
        if (choix != JOptionPane.YES_OPTION) return;
        try {
            if (rmiService.annulerRendezVous(rdv.getId(), patientId)) {
                afficherSucces("Rendez-vous annulé ; le créneau est de nouveau disponible.");
                actualiserDonnees();
            } else {
                afficherErreur("Ce rendez-vous ne peut pas être annulé depuis ce compte.");
            }
        } catch (Exception e) {
            afficherErreur("Erreur pendant l'annulation : " + e.getMessage());
        }
    }

    private JButton creerBouton(String texte, Color fond, Color texteCouleur) {
        JButton bouton = new JButton(texte);
        bouton.setBackground(fond);
        bouton.setForeground(texteCouleur);
        bouton.setFont(new Font("SansSerif", Font.BOLD, 12));
        bouton.setFocusPainted(false);
        return bouton;
    }

    private void afficherErreur(String texte) {
        lblFeedback.setForeground(ROUGE);
        lblFeedback.setText("✖ " + texte);
    }

    private void afficherSucces(String texte) {
        lblFeedback.setForeground(new Color(0x1E, 0x6F, 0x50));
        lblFeedback.setText("✔ " + texte);
    }

    private static final class CourbeTemperatures extends JPanel {
        private static final long serialVersionUID = 1L;
        private List<Mesure> mesures = List.of();

        CourbeTemperatures() {
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(700, 135));
        }

        void mettreAJour(List<Mesure> nouvellesMesures) {
            mesures = new ArrayList<>(nouvellesMesures);
            mesures.sort(Comparator.comparing(Mesure::getDateMesure));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int gauche = 48;
            int droite = getWidth() - 18;
            int haut = 16;
            int bas = getHeight() - 28;
            g.setColor(new Color(0xE8, 0xEF, 0xF3));
            for (int i = 0; i < 4; i++) {
                int y = haut + (bas - haut) * i / 3;
                g.drawLine(gauche, y, droite, y);
            }
            if (mesures.isEmpty()) {
                g.setColor(Color.GRAY);
                g.drawString("Aucun relevé de température disponible.", gauche + 12, (haut + bas) / 2);
                g.dispose();
                return;
            }
            double min = mesures.stream().mapToDouble(Mesure::getTemperature).min().orElse(0);
            double max = mesures.stream().mapToDouble(Mesure::getTemperature).max().orElse(1);
            if (max - min < 0.1) {
                min -= 0.5;
                max += 0.5;
            } else {
                min -= 0.2;
                max += 0.2;
            }
            g.setColor(BLEU);
            g.setFont(new Font("SansSerif", Font.PLAIN, 10));
            g.drawString(String.format(Locale.FRANCE, "%.1f °C", max), 4, haut + 4);
            g.drawString(String.format(Locale.FRANCE, "%.1f °C", min), 4, bas);
            g.setColor(new Color(0x0D, 0x94, 0x88));
            g.setStroke(new java.awt.BasicStroke(2.5f));
            int n = mesures.size();
            int oldX = 0;
            int oldY = 0;
            for (int i = 0; i < n; i++) {
                Mesure mesure = mesures.get(i);
                int x = n == 1 ? (gauche + droite) / 2 : gauche + (droite - gauche) * i / (n - 1);
                int y = bas - (int) ((mesure.getTemperature() - min) / (max - min) * (bas - haut));
                if (i > 0) g.drawLine(oldX, oldY, x, y);
                g.fillOval(x - 4, y - 4, 8, 8);
                oldX = x;
                oldY = y;
            }
            g.dispose();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new InterfacePatient().setVisible(true));
    }
}

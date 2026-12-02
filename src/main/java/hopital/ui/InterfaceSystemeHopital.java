package hopital.ui;

import hopital.jms.AlerteJmsConsumer;
import hopital.model.Alerte;
import hopital.model.Mesure;
import hopital.model.Patient;
import hopital.model.Utilisateur;
import hopital.rmi.HopitalRmiService;
import hopital.rmi.ServeurRMI;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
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
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class InterfaceSystemeHopital extends JFrame {
    private static final long serialVersionUID = 1L;

    // Palette claire et apaisante (style "L'HÔPITAL" en relief doux)
    private static final Color FOND_CIEL = new Color(0xD8, 0xEE, 0xF6);
    private static final Color CARTE_BLANC = new Color(0xFF, 0xFF, 0xFF);
    private static final Color CARTE_CREME = new Color(0xF8, 0xF2, 0xE8);
    private static final Color VERT_SAUGE = new Color(0x86, 0xC6, 0xB2);
    private static final Color BLEU_HOPITAL = new Color(0x42, 0x85, 0xAC);
    private static final Color BLEU_FONCE = new Color(0x23, 0x52, 0x70);
    private static final Color BORDURE_DOUCE = new Color(0xB9, 0xD7, 0xE6);
    private static final Color ROUGE_ALERTE = new Color(0xC9, 0x4A, 0x4A);

    private HopitalRmiService rmiService;
    private AlerteJmsConsumer jmsConsumer;
    private Timer timerRafraichissement;
    private final Utilisateur utilisateur;

    private JLabel lblStatutRmi;
    private JLabel lblStatutJms;
    private JPanel grilleBlocsPatients;
    private JTextField txtRecherchePatient;
    private List<Patient> patientsAffiches = List.of();
    private final Map<Integer, BlocPatientPanel> blocsParPatient = new HashMap<>();

    public InterfaceSystemeHopital() {
        this(null);
    }

    public InterfaceSystemeHopital(Utilisateur utilisateur) {
        this.utilisateur = utilisateur;
        setTitle("Smart Hospital — Système Central & Supervision par Patient");
        setSize(1060, 680);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        connecterRmi();
        initialiserInterface();
        demarrerJms();
        rafraichirBlocsPatients();

        // Rafraîchissement automatique toutes les 4 secondes pour refléter les mesures TCP
        timerRafraichissement = new Timer(4000, e -> rafraichirBlocsPatients());
        timerRafraichissement.start();
    }

    private void connecterRmi() {
        try {
            Registry registry = LocateRegistry.getRegistry("localhost", ServeurRMI.PORT_RMI);
            rmiService = (HopitalRmiService) registry.lookup(ServeurRMI.NOM_SERVICE);
        } catch (Exception e) {
            rmiService = null;
        }
    }

    private void demarrerJms() {
        jmsConsumer = new AlerteJmsConsumer();
        jmsConsumer.demarrerEcoute(messageJms -> SwingUtilities.invokeLater(() -> {
            lblStatutJms.setText("● JMS Actif (alerte reçue)");
            lblStatutJms.setForeground(new Color(0x1E, 0x6F, 0x50));
            rafraichirBlocsPatients();
        }));
    }

    private Border creerBordureRelief(Color fondCarte) {
        Border ombreDouce = new EmptyBorder(0, 0, 4, 4);
        Border contour = new CompoundBorder(
                new LineBorder(BORDURE_DOUCE, 1, true),
                new EmptyBorder(12, 14, 12, 14)
        );
        JPanel unused = new JPanel();
        unused.setBackground(fondCarte);
        return new CompoundBorder(ombreDouce, contour);
    }

    private void initialiserInterface() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(FOND_CIEL);
        root.setBorder(new EmptyBorder(14, 16, 14, 16));
        setContentPane(root);

        // En-tête
        JPanel header = new JPanel(new BorderLayout(10, 4));
        header.setBackground(CARTE_BLANC);
        header.setBorder(creerBordureRelief(CARTE_BLANC));

        JLabel titre = new JLabel("SYSTÈME HÔPITAL — SUIVI PAR PATIENT (TEMPÉRATURE, FC & ALERTES)");
        titre.setFont(new Font("SansSerif", Font.BOLD, 17));
        titre.setForeground(BLEU_FONCE);

        JLabel sousTitre = new JLabel("Un bloc dédié par patient : constantes vitales en direct et alertes propres au patient.");
        sousTitre.setFont(new Font("SansSerif", Font.PLAIN, 12));
        sousTitre.setForeground(BLEU_HOPITAL);

        JPanel titres = new JPanel();
        titres.setLayout(new BoxLayout(titres, BoxLayout.Y_AXIS));
        titres.setOpaque(false);
        titres.add(titre);
        titres.add(Box.createVerticalStrut(3));
        titres.add(sousTitre);

        JPanel statuts = new JPanel();
        statuts.setLayout(new BoxLayout(statuts, BoxLayout.Y_AXIS));
        statuts.setOpaque(false);

        lblStatutRmi = new JLabel(rmiService != null ? "● RMI Connecté" : "○ RMI Hors ligne", SwingConstants.RIGHT);
        lblStatutRmi.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblStatutRmi.setForeground(rmiService != null ? new Color(0x2E, 0x85, 0x66) : ROUGE_ALERTE);

        lblStatutJms = new JLabel("● JMS Écoute topic", SwingConstants.RIGHT);
        lblStatutJms.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblStatutJms.setForeground(BLEU_HOPITAL);

        JButton btnActualiser = new JButton("Actualiser maintenant");
        btnActualiser.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnActualiser.setBackground(VERT_SAUGE);
        btnActualiser.setForeground(new Color(0x16, 0x3B, 0x2E));
        btnActualiser.setFocusPainted(false);
        btnActualiser.addActionListener(e -> rafraichirBlocsPatients());

        JButton btnEspacePatient = new JButton("Ouvrir l'espace Patient");
        btnEspacePatient.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnEspacePatient.setBackground(BLEU_HOPITAL);
        btnEspacePatient.setForeground(Color.WHITE);
        btnEspacePatient.setFocusPainted(false);
        btnEspacePatient.addActionListener(e ->
                SwingUtilities.invokeLater(() -> new InterfacePatient(utilisateur).setVisible(true)));

        JButton btnEspaceMedecin = new JButton("Ouvrir l'espace Médecin");
        btnEspaceMedecin.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnEspaceMedecin.setBackground(BLEU_FONCE);
        btnEspaceMedecin.setForeground(Color.WHITE);
        btnEspaceMedecin.setFocusPainted(false);
        btnEspaceMedecin.addActionListener(e ->
                SwingUtilities.invokeLater(() -> new InterfaceMedecin(utilisateur, true).setVisible(true)));

        statuts.add(lblStatutRmi);
        statuts.add(lblStatutJms);
        statuts.add(Box.createVerticalStrut(4));
        statuts.add(btnEspacePatient);
        statuts.add(Box.createVerticalStrut(4));
        statuts.add(btnEspaceMedecin);
        statuts.add(Box.createVerticalStrut(4));
        statuts.add(btnActualiser);
        JButton btnRetour = new JButton("← Retour à la connexion");
        btnRetour.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnRetour.setBackground(new Color(0xE3, 0xEC, 0xF0));
        btnRetour.setForeground(BLEU_FONCE);
        btnRetour.setFocusPainted(false);
        btnRetour.addActionListener(e -> dispose());
        statuts.add(Box.createVerticalStrut(4));
        statuts.add(btnRetour);

        header.add(titres, BorderLayout.WEST);
        header.add(statuts, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        // Grille : un bloc par patient
        grilleBlocsPatients = new JPanel(new GridLayout(0, 2, 14, 14));
        grilleBlocsPatients.setBackground(FOND_CIEL);

        JScrollPane scrollPane = new JScrollPane(grilleBlocsPatients);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        JPanel barreRecherche = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        barreRecherche.setOpaque(false);
        JLabel lblRecherche = new JLabel("Rechercher un patient :");
        lblRecherche.setForeground(BLEU_FONCE);
        lblRecherche.setFont(new Font("SansSerif", Font.BOLD, 12));
        txtRecherchePatient = new JTextField(28);
        txtRecherchePatient.setToolTipText("Saisir tout ou partie du nom du patient");
        txtRecherchePatient.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                appliquerFiltrePatients();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                appliquerFiltrePatients();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                appliquerFiltrePatients();
            }
        });
        barreRecherche.add(lblRecherche);
        barreRecherche.add(txtRecherchePatient);

        JPanel contenuPatients = new JPanel(new BorderLayout(8, 8));
        contenuPatients.setOpaque(false);
        contenuPatients.add(barreRecherche, BorderLayout.NORTH);
        contenuPatients.add(scrollPane, BorderLayout.CENTER);
        root.add(contenuPatients, BorderLayout.CENTER);
    }

    private void rafraichirBlocsPatients() {
        if (rmiService == null) {
            connecterRmi();
        }
        if (rmiService == null) {
            lblStatutRmi.setText("○ RMI Hors ligne");
            lblStatutRmi.setForeground(ROUGE_ALERTE);
            return;
        }

        lblStatutRmi.setText("● RMI Connecté");
        lblStatutRmi.setForeground(new Color(0x2E, 0x85, 0x66));

        try {
            List<Patient> patients = rmiService.getPatients();
            Set<Integer> idsPatients = new HashSet<>();
            for (Patient p : patients) {
                idsPatients.add(p.getId());
                BlocPatientPanel bloc = blocsParPatient.computeIfAbsent(
                        p.getId(), id -> new BlocPatientPanel(p));
                List<Mesure> mesures = rmiService.getMesures(p.getId());
                List<Alerte> alertes = rmiService.getAlertesParPatient(p.getId());
                bloc.mettreAJour(p, mesures, alertes);
            }
            blocsParPatient.keySet().retainAll(idsPatients);
            patientsAffiches = patients;
            appliquerFiltrePatients();
        } catch (Exception e) {
            lblStatutRmi.setText("○ Erreur lecture RMI");
            lblStatutRmi.setForeground(ROUGE_ALERTE);
        }
    }

    private void appliquerFiltrePatients() {
        if (grilleBlocsPatients == null) return;
        String terme = normaliserRecherche(txtRecherchePatient.getText());
        grilleBlocsPatients.removeAll();
        int correspondances = 0;
        for (Patient patient : patientsAffiches) {
            if (terme.isEmpty() || normaliserRecherche(patient.getNom()).contains(terme)) {
                grilleBlocsPatients.add(blocsParPatient.get(patient.getId()));
                correspondances++;
            }
        }
        if (correspondances == 0) {
            String message = patientsAffiches.isEmpty()
                    ? "Aucun patient enregistré."
                    : "Aucun patient ne correspond à cette recherche.";
            JLabel vide = new JLabel(message, SwingConstants.CENTER);
            vide.setForeground(BLEU_FONCE);
            grilleBlocsPatients.add(vide);
        }
        grilleBlocsPatients.revalidate();
        grilleBlocsPatients.repaint();
    }

    private String normaliserRecherche(String texte) {
        return Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    @Override
    public void dispose() {
        if (timerRafraichissement != null) {
            timerRafraichissement.stop();
        }
        if (jmsConsumer != null) {
            jmsConsumer.arreter();
        }
        super.dispose();
    }

    private static final class BlocPatientPanel extends JPanel {
        private static final long serialVersionUID = 1L;

        private final JLabel lblEnTete;
        private final JLabel lblConstantes;
        private final JTextArea zoneMesures;
        private final JTextArea zoneAlertes;

        BlocPatientPanel(Patient patient) {
            setLayout(new BorderLayout(8, 8));
            setBackground(CARTE_BLANC);
            setPreferredSize(new Dimension(460, 250));
            setBorder(new CompoundBorder(
                    new EmptyBorder(0, 0, 4, 4),
                    new CompoundBorder(
                            new LineBorder(BORDURE_DOUCE, 1, true),
                            new EmptyBorder(12, 14, 12, 14)
                    )
            ));

            JPanel haut = new JPanel();
            haut.setLayout(new BoxLayout(haut, BoxLayout.Y_AXIS));
            haut.setBackground(CARTE_CREME);
            haut.setBorder(new CompoundBorder(
                    new LineBorder(BORDURE_DOUCE, 1, true),
                    new EmptyBorder(8, 10, 8, 10)
            ));

            lblEnTete = new JLabel("Patient #" + patient.getId() + " — " + patient.getNom() + " (" + patient.getAge() + " ans)");
            lblEnTete.setFont(new Font("SansSerif", Font.BOLD, 14));
            lblEnTete.setForeground(BLEU_FONCE);

            lblConstantes = new JLabel("Température : -- °C  |  Fréquence cardiaque : -- bpm");
            lblConstantes.setFont(new Font("SansSerif", Font.BOLD, 12));
            lblConstantes.setForeground(BLEU_HOPITAL);

            haut.add(lblEnTete);
            haut.add(Box.createVerticalStrut(4));
            haut.add(lblConstantes);

            JPanel corps = new JPanel(new GridLayout(1, 2, 10, 0));
            corps.setOpaque(false);

            zoneMesures = new JTextArea();
            zoneMesures.setEditable(false);
            zoneMesures.setFont(new Font("Monospaced", Font.PLAIN, 11));
            zoneMesures.setBackground(new Color(0xF6, 0xFB, 0xFD));

            JPanel pMesures = new JPanel(new BorderLayout(4, 4));
            pMesures.setOpaque(false);
            JLabel lblM = new JLabel("Dernières mesures");
            lblM.setFont(new Font("SansSerif", Font.BOLD, 11));
            lblM.setForeground(BLEU_FONCE);
            pMesures.add(lblM, BorderLayout.NORTH);
            pMesures.add(new JScrollPane(zoneMesures), BorderLayout.CENTER);

            zoneAlertes = new JTextArea();
            zoneAlertes.setEditable(false);
            zoneAlertes.setFont(new Font("SansSerif", Font.PLAIN, 11));
            zoneAlertes.setForeground(ROUGE_ALERTE);
            zoneAlertes.setBackground(CARTE_CREME);

            JPanel pAlertes = new JPanel(new BorderLayout(4, 4));
            pAlertes.setOpaque(false);
            JLabel lblA = new JLabel("Alertes du patient");
            lblA.setFont(new Font("SansSerif", Font.BOLD, 11));
            lblA.setForeground(ROUGE_ALERTE);
            pAlertes.add(lblA, BorderLayout.NORTH);
            pAlertes.add(new JScrollPane(zoneAlertes), BorderLayout.CENTER);

            corps.add(pMesures);
            corps.add(pAlertes);

            add(haut, BorderLayout.NORTH);
            add(corps, BorderLayout.CENTER);
        }

        void mettreAJour(Patient p, List<Mesure> mesures, List<Alerte> alertes) {
            lblEnTete.setText("Patient #" + p.getId() + " — " + p.getNom() + " (" + p.getAge() + " ans)");

            if (mesures != null && !mesures.isEmpty()) {
                Mesure derniere = mesures.get(0);
                lblConstantes.setText("Température : " + derniere.getTemperature() + " °C  |  Fréquence cardiaque : "
                        + derniere.getFrequenceCardiaque() + " bpm");

                StringBuilder sbM = new StringBuilder();
                int limiteM = Math.min(mesures.size(), 6);
                for (int i = 0; i < limiteM; i++) {
                    Mesure m = mesures.get(i);
                    sbM.append(m.getTemperature()).append("°C | ")
                            .append(m.getFrequenceCardiaque()).append(" bpm");
                    if (m.getDateMesure() != null) {
                        sbM.append(" (").append(m.getDateMesure()).append(")");
                    }
                    sbM.append("\n");
                }
                zoneMesures.setText(sbM.toString());
            } else {
                lblConstantes.setText("Température : -- °C  |  Fréquence cardiaque : -- bpm");
                zoneMesures.setText("Aucune mesure enregistrée.");
            }

            if (alertes != null && !alertes.isEmpty()) {
                StringBuilder sbA = new StringBuilder();
                int limiteA = Math.min(alertes.size(), 5);
                for (int i = 0; i < limiteA; i++) {
                    Alerte a = alertes.get(i);
                    sbA.append("• ").append(a.getMessage());
                    if (a.getDateAlerte() != null) {
                        sbA.append(" [").append(a.getDateAlerte()).append("]");
                    }
                    sbA.append("\n");
                }
                zoneAlertes.setText(sbA.toString());
            } else {
                zoneAlertes.setText("Aucune alerte pour ce patient.");
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new InterfaceSystemeHopital().setVisible(true));
    }
}
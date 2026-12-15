package hopital.ui;

import hopital.model.Alerte;
import hopital.model.EtatVital;
import hopital.model.Mesure;
import hopital.model.PatientSurveille;
import hopital.model.SeuilsVitaux;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Fiche rapide d'un patient (ouverte par double-clic sur le tableau de bord). */
public class DialogueDossierPatient extends JDialog {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final CourbeVitale courbeTemperature = new CourbeVitale(CourbeVitale.Grandeur.TEMPERATURE);
    private final CourbeVitale courbePouls = new CourbeVitale(CourbeVitale.Grandeur.POULS);
    private final DefaultTableModel modeleAlertes = new DefaultTableModel(
            new Object[]{"Date / Heure", "Temp. (°C)", "FC (bpm)", "Message"}, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel lblMessage = new JLabel(" ");

    public DialogueDossierPatient(java.awt.Window parent, PatientSurveille patient) {
        super(parent, "Dossier — " + patient.nom(), ModalityType.MODELESS);
        setSize(760, 640);
        setLocationRelativeTo(parent);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel racine = new JPanel(new BorderLayout(10, 10));
        racine.setBackground(Style.FOND);
        racine.setBorder(new EmptyBorder(12, 14, 12, 14));
        setContentPane(racine);

        JPanel entete = new JPanel(new BorderLayout(10, 4));
        entete.setBackground(Style.BLANC);
        entete.setBorder(Style.carte(10));
        JPanel identite = new JPanel();
        identite.setOpaque(false);
        identite.setLayout(new BoxLayout(identite, BoxLayout.Y_AXIS));
        identite.add(Style.titre(patient.nom(), Style.BLEU_FONCE, 17));
        identite.add(Box.createVerticalStrut(3));
        JLabel service = new JLabel(patient.service() + " — " + patient.chambre());
        service.setForeground(Style.BLEU);
        identite.add(service);
        entete.add(identite, BorderLayout.WEST);

        EtatVital etat = patient.etat();
        JLabel puce = new JLabel(String.format(Locale.FRANCE, "%s  ·  %.1f °C  ·  %d bpm",
                etat.libelle(), patient.temperature(), patient.frequenceCardiaque()), SwingConstants.CENTER);
        puce.setOpaque(true);
        puce.setFont(Style.police(Font.BOLD, 13));
        puce.setBorder(new EmptyBorder(8, 14, 8, 14));
        puce.setBackground(etat == EtatVital.CRITIQUE ? Style.ROSE_FOND
                : etat == EtatVital.ATTENTION ? Style.ORANGE_FOND : new Color(0xDD, 0xF2, 0xE6));
        puce.setForeground(etat == EtatVital.CRITIQUE ? Style.ROUGE
                : etat == EtatVital.ATTENTION ? Style.ORANGE : Style.VERT_TEXTE);
        entete.add(puce, BorderLayout.EAST);
        racine.add(entete, BorderLayout.NORTH);

        JPanel centre = new JPanel();
        centre.setOpaque(false);
        centre.setLayout(new BoxLayout(centre, BoxLayout.Y_AXIS));
        centre.add(carteCourbe("Température — derniers relevés", courbeTemperature));
        centre.add(Box.createVerticalStrut(10));
        centre.add(carteCourbe("Pouls (fréquence cardiaque) — derniers relevés", courbePouls));
        centre.add(Box.createVerticalStrut(10));

        JTable tableAlertes = new JTable(modeleAlertes);
        Style.styliserTable(tableAlertes);
        tableAlertes.getColumnModel().getColumn(0).setPreferredWidth(140);
        tableAlertes.getColumnModel().getColumn(1).setPreferredWidth(70);
        tableAlertes.getColumnModel().getColumn(2).setPreferredWidth(70);
        tableAlertes.getColumnModel().getColumn(3).setPreferredWidth(260);
        tableAlertes.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc,
                                                           int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                setHorizontalAlignment(col == 3 || col == 0 ? SwingConstants.LEFT : SwingConstants.CENTER);
                setForeground(col == 1 || col == 2 ? Style.ROUGE : new Color(0x2B, 0x3A, 0x45));
                return this;
            }
        });
        JPanel carteAlertes = new JPanel(new BorderLayout(6, 6));
        carteAlertes.setBackground(Style.CREME);
        carteAlertes.setBorder(Style.carte(10));
        carteAlertes.add(Style.titre("Dernières alertes de ce patient", Style.ROUGE, 13), BorderLayout.NORTH);
        carteAlertes.add(Style.defilement(tableAlertes), BorderLayout.CENTER);
        carteAlertes.setPreferredSize(new Dimension(700, 190));
        centre.add(carteAlertes);
        racine.add(centre, BorderLayout.CENTER);

        JPanel pied = new JPanel(new BorderLayout());
        pied.setOpaque(false);
        lblMessage.setForeground(Style.BLEU_FONCE);
        pied.add(lblMessage, BorderLayout.CENTER);
        JButton fermer = Style.bouton("Fermer", Style.BLEU, Color.WHITE);
        fermer.addActionListener(e -> dispose());
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        boutons.setOpaque(false);
        boutons.add(fermer);
        pied.add(boutons, BorderLayout.EAST);
        racine.add(pied, BorderLayout.SOUTH);

        charger(patient.patientId());
    }

    private JPanel carteCourbe(String titre, CourbeVitale courbe) {
        JPanel carte = new JPanel(new BorderLayout(6, 6));
        carte.setBackground(Style.BLANC);
        carte.setBorder(Style.carte(10));
        carte.add(Style.titre(titre, Style.BLEU_FONCE, 13), BorderLayout.NORTH);
        carte.add(courbe, BorderLayout.CENTER);
        carte.setPreferredSize(new Dimension(700, 175));
        carte.setMaximumSize(new Dimension(Integer.MAX_VALUE, 190));
        return carte;
    }

    private record Donnees(List<Mesure> mesures, List<Alerte> alertes) {
    }

    private void charger(int patientId) {
        lblMessage.setText("Chargement…");
        new SwingWorker<Donnees, Void>() {
            @Override
            protected Donnees doInBackground() throws Exception {
                var service = ServiceHopital.obtenir();
                return new Donnees(service.getDernieresMesures(patientId, CourbeVitale.MAX_POINTS),
                        service.getAlertesParPatient(patientId));
            }

            @Override
            protected void done() {
                try {
                    Donnees d = get();
                    List<Mesure> mesures = d.mesures().stream()
                            .sorted(Comparator.comparing(Mesure::getDateMesure)).toList();
                    courbeTemperature.mettreAJour(mesures);
                    courbePouls.mettreAJour(mesures);
                    modeleAlertes.setRowCount(0);
                    d.alertes().stream().limit(12).forEach(a -> modeleAlertes.addRow(new Object[]{
                            a.getDateAlerte().format(DATE_HEURE),
                            a.getTemperature() == null ? "-"
                                    : String.format(Locale.FRANCE, "%.1f", a.getTemperature()),
                            a.getFrequenceCardiaque() == null ? "-" : a.getFrequenceCardiaque(),
                            a.messageLisible()}));
                    lblMessage.setText(d.alertes().isEmpty()
                            ? "Aucune alerte pour ce patient."
                            : "Seuils : température au-dessus de " + SeuilsVitaux.TEMP_CRITIQUE
                                    + " °C ou pouls au-dessus de " + SeuilsVitaux.FC_CRITIQUE + " bpm.");
                } catch (Exception e) {
                    ServiceHopital.oublier();
                    lblMessage.setText(ServiceHopital.messageClair(e));
                }
            }
        }.execute();
    }
}

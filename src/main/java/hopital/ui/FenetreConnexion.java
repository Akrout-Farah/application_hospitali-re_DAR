package hopital.ui;

import hopital.model.Utilisateur;
import hopital.model.Patient;
import hopital.rmi.HopitalRmiService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.rmi.registry.LocateRegistry;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javafx.util.StringConverter;

public class FenetreConnexion {

    private static final String BOUTON = "-fx-background-color: #37866B; -fx-text-fill: white; "
            + "-fx-font-weight: bold; -fx-background-radius: 14; -fx-padding: 10 20;";

    private final Stage stage;
    private final Consumer<Utilisateur> apresConnexion;
    private final Label message = new Label();
    private final TabPane onglets = new TabPane();
    private final TextField champIdentifiant = new TextField();
    private HopitalRmiService service;

    public FenetreConnexion(Stage stage, Consumer<Utilisateur> apresConnexion) {
        this.stage = stage;
        this.apresConnexion = apresConnexion;
    }

    public void afficher() {
        Tab connexion = new Tab("Se connecter", formulaireConnexion());
        Tab creation = new Tab("Créer un compte", formulaireCreation());
        connexion.setClosable(false);
        creation.setClosable(false);
        onglets.getTabs().addAll(connexion, creation);
        onglets.getSelectionModel().selectedItemProperty().addListener((o, ancien, nouveau) -> message.setText(""));

        Label titre = new Label("Hôpital connecté");
        titre.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #2F4A43;");
        message.setWrapText(true);

        VBox carte = new VBox(14, titre, message, onglets);
        carte.setPadding(new Insets(28));
        carte.setMaxWidth(420);
        carte.setStyle("-fx-background-color: white; -fx-background-radius: 24; "
                + "-fx-effect: dropshadow(gaussian, rgba(80,140,115,0.30), 24, 0, 0, 8);");

        VBox racine = new VBox(carte);
        racine.setAlignment(Pos.CENTER);
        racine.setStyle("-fx-background-color: linear-gradient(to bottom, #DDF2E6, #F4F8EC);");

        stage.setTitle("Hôpital connecté");
        stage.setScene(new Scene(racine, 520, 640));
        stage.show();
    }

    private VBox formulaireConnexion() {
        champIdentifiant.setPromptText("Identifiant");
        PasswordField mdp = new PasswordField();
        mdp.setPromptText("Mot de passe");

        Button valider = new Button("Se connecter");
        valider.setStyle(BOUTON);
        valider.setOnAction(e -> {
            String u = champIdentifiant.getText().trim();
            String p = mdp.getText();
            if (u.isEmpty() || p.isEmpty()) {
                erreur("Remplis l'identifiant et le mot de passe.");
                return;
            }
            info("Connexion en cours…");
            appeler(() -> serveur().authentifier(u, p), utilisateur -> {
                if (utilisateur == null) erreur("Identifiant ou mot de passe incorrect.");
                else apresConnexion.accept(utilisateur);
            });
        });
        mdp.setOnAction(e -> valider.fire());

        Hyperlink lien = new Hyperlink("Pas encore de compte ? Créer un compte");
        lien.setOnAction(e -> onglets.getSelectionModel().select(1));

        VBox form = new VBox(12, champIdentifiant, mdp, valider, lien);
        form.setPadding(new Insets(16, 0, 0, 0));
        return form;
    }

    private VBox formulaireCreation() {
        ComboBox<String> role = new ComboBox<>();
        role.getItems().addAll("Patient", "Médecin", "Administrateur");
        role.setValue("Patient");
        role.setMaxWidth(Double.MAX_VALUE);

        Label patientLabel = new Label("Dossier patient à associer");
        ComboBox<Patient> patient = new ComboBox<>();
        patient.setPromptText("Sélectionne ton dossier patient");
        patient.setMaxWidth(Double.MAX_VALUE);
        patient.setConverter(new StringConverter<>() {
            @Override
            public String toString(Patient value) {
                return value == null ? "" : "#" + value.getId() + " — " + value.getNom()
                        + " (" + value.getAge() + " ans)";
            }

            @Override
            public Patient fromString(String value) {
                return null;
            }
        });

        TextField nom = new TextField();
        nom.setPromptText("Nom complet");
        TextField identifiant = new TextField();
        identifiant.setPromptText("Identifiant (3 à 20 caractères)");
        PasswordField mdp = new PasswordField();
        mdp.setPromptText("Mot de passe (6 caractères minimum)");
        PasswordField confirmation = new PasswordField();
        confirmation.setPromptText("Confirmer le mot de passe");

        TextField specialite = new TextField();
        specialite.setPromptText("Spécialité médicale");
        specialite.setVisible(false);
        specialite.setManaged(false);

        PasswordField code = new PasswordField();
        code.setPromptText("Code d'inscription donné par l'hôpital");
        code.setVisible(false);
        code.setManaged(false);
        role.valueProperty().addListener((observable, ancienRole, nouveauRole) -> {
            boolean besoinCode = !"Patient".equals(nouveauRole);
            code.setVisible(besoinCode);
            code.setManaged(besoinCode);
            boolean besoinPatient = "Patient".equals(nouveauRole);
            patientLabel.setVisible(besoinPatient);
            patientLabel.setManaged(besoinPatient);
            patient.setVisible(besoinPatient);
            patient.setManaged(besoinPatient);
            boolean besoinSpecialite = "Médecin".equals(nouveauRole);
            specialite.setVisible(besoinSpecialite);
            specialite.setManaged(besoinSpecialite);
            if (besoinPatient && patient.getItems().isEmpty()) {
                chargerPatientsDisponibles(patient);
            }
        });
        chargerPatientsDisponibles(patient);

        Button creer = new Button("Créer mon compte");
        creer.setStyle(BOUTON);
        creer.setOnAction(e -> {
            String n = nom.getText().trim();
            String u = identifiant.getText().trim();
            String p = mdp.getText();
            String c = code.getText();
            String s = specialite.getText().trim();
            Patient patientSelectionne = patient.getValue();
            String r = switch (role.getValue()) {
                case "Médecin" -> "MEDECIN";
                case "Administrateur" -> "ADMIN";
                default -> "PATIENT";
            };
            if (n.isEmpty() || u.isEmpty() || p.isEmpty()) {
                erreur("Remplis tous les champs.");
                return;
            }
            if (!p.equals(confirmation.getText())) {
                erreur("Les deux mots de passe ne sont pas identiques.");
                return;
            }
            if (!r.equals("PATIENT") && c.isEmpty()) {
                erreur("Entre le code d'inscription donné par l'hôpital.");
                return;
            }
            if (r.equals("MEDECIN") && s.isEmpty()) {
                erreur("Entre la spécialité du médecin.");
                return;
            }
            if (r.equals("PATIENT") && patientSelectionne == null) {
                erreur("Sélectionne un dossier patient disponible.");
                return;
            }
            info("Création du compte…");
            Integer patientId = patientSelectionne == null ? null : patientSelectionne.getId();
            appeler(() -> serveur().creerCompte(u, n, p, r, c, patientId, s), cree -> {
                if (cree) {
                    champIdentifiant.setText(u.toLowerCase());
                    nom.clear();
                    identifiant.clear();
                    mdp.clear();
                    confirmation.clear();
                    code.clear();
                    specialite.clear();
                    patient.setValue(null);
                    role.setValue("Patient");
                    chargerPatientsDisponibles(patient);
                    onglets.getSelectionModel().select(0);
                    info("Compte créé. Tu peux maintenant te connecter.");
                } else {
                    erreur("Cet identifiant existe déjà. Choisis-en un autre.");
                }
            });
        });

        VBox form = new VBox(12, role, patientLabel, patient, nom, identifiant, mdp,
                confirmation, specialite, code, creer);
        form.setPadding(new Insets(16, 0, 0, 0));
        return form;
    }

    private void chargerPatientsDisponibles(ComboBox<Patient> combo) {
        combo.setDisable(true);
        appeler(() -> serveur().getPatientsDisponibles(), patients -> {
            combo.getItems().setAll(patients);
            combo.setDisable(false);
            if (patients.isEmpty()) {
                erreur("Aucun dossier patient disponible. Demande à l'administrateur d'en ajouter.");
            }
        });
    }

    // ----- Appel RMI dans un thread à part pour ne pas bloquer la fenêtre -----
    private <T> void appeler(Callable<T> action, Consumer<T> succes) {
        new Thread(() -> {
            try {
                T resultat = action.call();
                Platform.runLater(() -> succes.accept(resultat));
            } catch (Exception e) {
                if (e instanceof java.rmi.RemoteException) service = null; // on se reconnectera au prochain essai
                Platform.runLater(() -> erreur(messageClair(e)));
            }
        }).start();
    }

    private HopitalRmiService serveur() throws Exception {
        if (service == null) {
            service = (HopitalRmiService) LocateRegistry.getRegistry("localhost", 1099).lookup("HopitalService");
        }
        return service;
    }

    private String messageClair(Exception e) {
        if (e instanceof IllegalStateException || e instanceof IllegalArgumentException) return e.getMessage();
        if (e instanceof java.rmi.ConnectException || e instanceof java.rmi.NotBoundException)
            return "Serveur RMI injoignable. Lance d'abord ServeurRMI.";
        if (e instanceof java.rmi.RemoteException) return "Erreur du serveur : vérifie que MySQL est démarré.";
        return "Erreur : " + e.getMessage();
    }

    private void info(String texte) {
        message.setText(texte);
        message.setStyle("-fx-text-fill: #34665A; -fx-font-weight: bold;");
    }

    private void erreur(String texte) {
        message.setText(texte);
        message.setStyle("-fx-text-fill: #9A5750; -fx-font-weight: bold;");
    }
}
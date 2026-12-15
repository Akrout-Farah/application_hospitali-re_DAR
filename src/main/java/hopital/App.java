package hopital;

import hopital.model.Utilisateur;
import hopital.ui.FenetreConnexion;
import hopital.ui.InterfaceMedecin;
import hopital.ui.InterfacePatient;
import hopital.ui.InterfaceSystemeHopital;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class App extends Application {

    private static final String FOND = "-fx-background-color: linear-gradient(to bottom, #DDF2E6, #F4F8EC);";

    @Override
    public void start(Stage stage) {
        Platform.setImplicitExit(false);
        stage.setOnCloseRequest(event -> Platform.exit());
        preparerPuisAfficherConnexion(stage);
    }

    @Override
    public void stop() {
        // Arrête aussi tout ce qui tourne en arrière-plan.
        System.exit(0);
    }

    /** Écran d'attente pendant que l'application prépare ses données (quelques secondes au premier lancement). */
    private void preparerPuisAfficherConnexion(Stage stage) {
        Label titre = new Label("Hôpital connecté");
        titre.setStyle("-fx-font-size: 26px; -fx-font-weight: bold; -fx-text-fill: #2F4A43;");
        Label message = new Label("Préparation de l'application…");
        message.setStyle("-fx-font-size: 14px; -fx-text-fill: #34665A;");
        message.setWrapText(true);
        message.setMaxWidth(380);
        ProgressIndicator attente = new ProgressIndicator();
        VBox racine = new VBox(18, titre, attente, message);
        racine.setAlignment(Pos.CENTER);
        racine.setPadding(new Insets(30));
        racine.setStyle(FOND);
        stage.setTitle("Hôpital connecté");
        stage.setScene(new Scene(racine, 520, 640));
        stage.show();

        Thread preparation = new Thread(() -> {
            try {
                DemarrageServices.demarrer();
                Platform.runLater(() -> afficherConnexion(stage));
            } catch (Exception e) {
                e.printStackTrace(); // détail technique : console uniquement
                Platform.runLater(() -> {
                    attente.setVisible(false);
                    attente.setManaged(false);
                    message.setText("Le système de l'hôpital n'a pas pu démarrer. "
                            + "Vérifiez que la base de données est allumée, puis réessayez.");
                    message.setStyle("-fx-font-size: 14px; -fx-text-fill: #9A5750; -fx-font-weight: bold;");
                    Button reessayer = new Button("Réessayer");
                    reessayer.setStyle("-fx-background-color: #37866B; -fx-text-fill: white; "
                            + "-fx-font-weight: bold; -fx-background-radius: 14; -fx-padding: 10 20;");
                    reessayer.setOnAction(ev -> preparerPuisAfficherConnexion(stage));
                    racine.getChildren().add(reessayer);
                });
            }
        }, "Preparation-Application");
        preparation.setDaemon(true);
        preparation.start();
    }

    private void afficherConnexion(Stage stage) {
        new FenetreConnexion(stage, utilisateur -> afficherAccueil(stage, utilisateur)).afficher();
    }

    private void afficherAccueil(Stage stage, Utilisateur u) {
        JFrame espace;
        switch (u.role()) {
            case "PATIENT" -> espace = new InterfacePatient(u);
            case "MEDECIN" -> espace = new InterfaceMedecin(u);
            case "ADMIN" -> espace = new InterfaceSystemeHopital(u);
            default -> {
                afficherRoleInconnu(stage, u);
                return;
            }
        }

        if (!espace.getTitle().contains(u.nomComplet())) {
            espace.setTitle(espace.getTitle() + " — " + u.nomComplet());
        }
        espace.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                Platform.runLater(() -> afficherConnexion(stage));
            }
        });
        stage.hide();
        SwingUtilities.invokeLater(() -> espace.setVisible(true));
    }

    private void afficherRoleInconnu(Stage stage, Utilisateur u) {
        Label message = new Label("Le rôle « " + u.role() + " » n’a pas d’espace associé.");
        message.setStyle("-fx-font-size: 18px; -fx-text-fill: #9A5750;");

        Button deconnexion = new Button("Retour à la connexion");
        deconnexion.setOnAction(e -> afficherConnexion(stage));

        VBox racine = new VBox(16, message, deconnexion);
        racine.setAlignment(Pos.CENTER);
        racine.setStyle(FOND);
        stage.setScene(new Scene(racine, 520, 640));
        stage.show();
    }

    public static void main(String[] args) {
        javax.swing.UIManager.put("ScrollBarUI", "hopital.ui.BarreInvisibleUI");
        launch(args);
    }
}

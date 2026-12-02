package hopital;

import hopital.model.Utilisateur;
import hopital.ui.FenetreConnexion;
import hopital.ui.InterfaceMedecin;
import hopital.ui.InterfacePatient;
import hopital.ui.InterfaceSystemeHopital;
import javafx.application.Platform;
import javafx.application.Application;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class App extends Application {

    @Override
    public void start(Stage stage) {
        Platform.setImplicitExit(false);
        stage.setOnCloseRequest(event -> Platform.exit());
        afficherConnexion(stage);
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

        espace.setTitle(espace.getTitle() + " — " + u.nomComplet());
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
        racine.setStyle("-fx-background-color: linear-gradient(to bottom, #DDF2E6, #F4F8EC);");
        stage.setScene(new Scene(racine, 520, 640));
        stage.show();
    }

    public static void main(String[] args) {
        javax.swing.UIManager.put("ScrollBarUI", "hopital.ui.BarreInvisibleUI");
        launch(args);
    }
}
package hopital.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class AppConfig {

    private static final Properties PROPRIETES = charger();

    private AppConfig() {
    }

    public static String lire(String cle) {
        String valeur = PROPRIETES.getProperty(cle);
        if (valeur == null) {
            throw new IllegalStateException("Propriété absente de config.properties : " + cle);
        }
        return valeur.trim();
    }

    public static String lireOuDefaut(String cle, String parDefaut) {
        String valeur = PROPRIETES.getProperty(cle);
        return valeur == null || valeur.isBlank() ? parDefaut : valeur.trim();
    }

    private static Properties charger() {
        Properties proprietes = new Properties();
        try (InputStream entree = AppConfig.class.getResourceAsStream("/config.properties")) {
            if (entree == null) {
                throw new IllegalStateException("Fichier config.properties introuvable dans les ressources.");
            }
            proprietes.load(entree);
            return proprietes;
        } catch (IOException e) {
            throw new IllegalStateException("Impossible de lire config.properties.", e);
        }
    }
}

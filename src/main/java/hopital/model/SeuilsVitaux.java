package hopital.model;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Seuils médicaux de démonstration, utilisés partout (capteurs, alertes, tableaux de bord)
 * pour que tous les écrans donnent le même verdict.
 * Ce prototype n'est pas un dispositif médical.
 */
public final class SeuilsVitaux {

    /** Critique si la température est strictement au-dessus de ce seuil (°C). */
    public static final double TEMP_CRITIQUE = 39.0;
    /** Critique si le pouls est strictement au-dessus de ce seuil (battements par minute). */
    public static final int FC_CRITIQUE = 150;
    /** À surveiller à partir de ce seuil (°C). */
    public static final double TEMP_ATTENTION = 38.0;
    /** À surveiller à partir de ce seuil (battements par minute). */
    public static final int FC_ATTENTION = 120;

    private static final Pattern MOTIF_TEMPERATURE =
            Pattern.compile("Temp[ée]rature\\s+([0-9]+(?:[.,][0-9]+)?)");
    private static final Pattern MOTIF_POULS =
            Pattern.compile("(?:Pouls|Fr[ée]quence)\\s+([0-9]+)");

    private SeuilsVitaux() {
    }

    public static EtatVital evaluer(double temperature, int pouls) {
        if (temperature > TEMP_CRITIQUE || pouls > FC_CRITIQUE) return EtatVital.CRITIQUE;
        if (temperature >= TEMP_ATTENTION || pouls >= FC_ATTENTION) return EtatVital.ATTENTION;
        return EtatVital.NORMAL;
    }

    public static boolean temperatureCritique(double temperature) {
        return temperature > TEMP_CRITIQUE;
    }

    public static boolean poulsCritique(int pouls) {
        return pouls > FC_CRITIQUE;
    }

    /** Texte enregistré en base pour une alerte critique. */
    public static String messageAlerte(double temperature, int pouls) {
        return String.format(Locale.ROOT, "ALERTE CRITIQUE - Température %.1f °C, Pouls %d bpm",
                temperature, pouls);
    }

    /** Explication courte, en langage courant, de ce qui a déclenché l'alerte. */
    public static String motifAlerte(Double temperature, Integer pouls) {
        boolean fievre = temperature != null && temperatureCritique(temperature);
        boolean tachy = pouls != null && poulsCritique(pouls);
        if (fievre && tachy) return "Fièvre + pouls élevés";
        if (fievre) return "Fièvre élevée";
        if (tachy) return "Pouls élevé";
        return "Constantes anormales";
    }

    /** Relit la température dans un ancien message d'alerte (alertes créées avant l'ajout des colonnes). */
    public static Double temperatureDepuisMessage(String message) {
        if (message == null) return null;
        Matcher m = MOTIF_TEMPERATURE.matcher(message);
        if (!m.find()) return null;
        try {
            return Double.parseDouble(m.group(1).replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Relit le pouls dans un ancien message d'alerte. */
    public static Integer poulsDepuisMessage(String message) {
        if (message == null) return null;
        Matcher m = MOTIF_POULS.matcher(message);
        if (!m.find()) return null;
        try {
            return Integer.parseInt(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

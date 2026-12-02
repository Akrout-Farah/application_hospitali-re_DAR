package hopital.model;

import java.io.Serializable;

public record Medecin(String nomComplet, String specialite) implements Serializable {
    private static final long serialVersionUID = 1L;

    @Override
    public String toString() {
        String libelleSpecialite = specialite == null || specialite.isBlank()
                ? "Spécialité non renseignée"
                : specialite;
        return libelleSpecialite + " — " + nomComplet;
    }
}

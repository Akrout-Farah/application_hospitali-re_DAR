package hopital.model;

import java.io.Serializable;

public record Utilisateur(int id, String username, String nomComplet, String role,
                          Integer patientId) implements Serializable {
    public Utilisateur(int id, String username, String nomComplet, String role) {
        this(id, username, nomComplet, role, null);
    }
}
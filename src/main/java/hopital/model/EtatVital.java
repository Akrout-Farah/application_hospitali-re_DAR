package hopital.model;

/** État de santé affiché à l'écran, déduit de la température et du pouls. */
public enum EtatVital {
    NORMAL("Normal"),
    ATTENTION("Attention"),
    CRITIQUE("Critique");

    private final String libelle;

    EtatVital(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}

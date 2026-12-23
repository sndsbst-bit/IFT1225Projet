package ca.umontreal.boussole.catalogue;

public enum TypeOffre {
    PROJET_SUPERVISE, POSTE_LABO, STAGE, SEMINAIRE, CONCOURS, ACTIVITE;

    /** Une offre encadrée passe par une demande ; une activité s'ajoute directement au plan. */
    public boolean exigeDemande() {
        return this == PROJET_SUPERVISE || this == POSTE_LABO || this == STAGE;
    }
}

package ca.umontreal.boussole.demandes;

import java.util.List;

public enum EtatDemande {
    ENVOYEE, RELANCEE, ACCEPTEE, REFUSEE, RETIREE, EXPIREE;

    public static final List<EtatDemande> EN_ATTENTE = List.of(ENVOYEE, RELANCEE);
    public static final List<EtatDemande> TRAITEES = List.of(ACCEPTEE, REFUSEE);

    public boolean estEnAttente() {
        return EN_ATTENTE.contains(this);
    }
}

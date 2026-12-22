package ca.umontreal.boussole.catalogue;

public enum EtatOffre {
    BROUILLON, EN_VALIDATION, PUBLIEE, RETIREE;

    public boolean peutPasserA(EtatOffre suivant) {
        return switch (this) {
            case BROUILLON -> suivant == EN_VALIDATION || suivant == PUBLIEE;
            case EN_VALIDATION -> suivant == PUBLIEE || suivant == BROUILLON;
            case PUBLIEE -> suivant == RETIREE;
            case RETIREE -> false;
        };
    }
}

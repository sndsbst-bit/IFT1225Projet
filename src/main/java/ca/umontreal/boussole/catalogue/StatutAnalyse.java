package ca.umontreal.boussole.catalogue;

/** Qualité de l'analyse des exigences faite par Planifium. */
public enum StatutAnalyse {
    EXACT, PARTIEL, MANUEL, AUCUNE;

    public static StatutAnalyse depuis(String texte) {
        return switch (texte == null ? "" : texte) {
            case "exact" -> EXACT;
            case "partial" -> PARTIEL;
            case "manual" -> MANUEL;
            default -> AUCUNE;
        };
    }
}

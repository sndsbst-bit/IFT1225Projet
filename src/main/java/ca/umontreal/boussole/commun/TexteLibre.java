package ca.umontreal.boussole.commun;

/** Limite commune des textes écrits par les personnes (message, motif, sujet, titre). */
public final class TexteLibre {

    public static final int LONGUEUR_MAX = 250;

    private TexteLibre() {
    }

    public static String verifier(String texte) {
        if (texte != null && texte.length() > LONGUEUR_MAX) {
            throw new RequeteInvalideException("Texte trop long : " + LONGUEUR_MAX + " caractères au maximum.");
        }
        return texte;
    }
}

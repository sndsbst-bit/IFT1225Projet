package ca.umontreal.boussole.catalogue;

import java.util.Locale;

public enum TypeBloc {
    OBLIGATOIRE, OPTION, CHOIX;

    /** Planifium renvoie le type tel que stocké, avec une casse variable. */
    public static TypeBloc depuis(String texte) {
        String t = texte == null ? "" : texte.toLowerCase(Locale.ROOT);
        if (t.startsWith("oblig")) {
            return OBLIGATOIRE;
        }
        return t.startsWith("choix") ? CHOIX : OPTION;
    }
}

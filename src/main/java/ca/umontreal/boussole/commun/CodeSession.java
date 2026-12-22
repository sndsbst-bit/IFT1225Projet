package ca.umontreal.boussole.commun;

import java.time.LocalDate;

import ca.umontreal.boussole.catalogue.Saison;

/** Code de session de Planifium : A26 (automne), H27 (hiver), E27 (été). */
public record CodeSession(Saison saison, int annee) implements Comparable<CodeSession> {

    public static CodeSession lire(String code) {
        if (code == null || !code.matches("[AHE]\\d{2}")) {
            throw new RequeteInvalideException("Session invalide : « " + code + " ». Exemple attendu : H27.");
        }
        Saison saison = switch (code.charAt(0)) {
            case 'H' -> Saison.HIVER;
            case 'E' -> Saison.ETE;
            default -> Saison.AUTOMNE;
        };
        return new CodeSession(saison, 2000 + Integer.parseInt(code.substring(1)));
    }

    public static CodeSession contenant(LocalDate date) {
        Saison saison = date.getMonthValue() <= 4 ? Saison.HIVER
                : date.getMonthValue() <= 8 ? Saison.ETE : Saison.AUTOMNE;
        return new CodeSession(saison, date.getYear());
    }

    public CodeSession suivante() {
        return switch (saison) {
            case HIVER -> new CodeSession(Saison.ETE, annee);
            case ETE -> new CodeSession(Saison.AUTOMNE, annee);
            case AUTOMNE -> new CodeSession(Saison.HIVER, annee + 1);
        };
    }

    public LocalDate fin() {
        return switch (saison) {
            case HIVER -> LocalDate.of(annee, 4, 30);
            case ETE -> LocalDate.of(annee, 8, 31);
            case AUTOMNE -> LocalDate.of(annee, 12, 31);
        };
    }

    @Override
    public int compareTo(CodeSession autre) {
        return fin().compareTo(autre.fin());
    }
}

package ca.umontreal.boussole.regles;

import java.util.List;

/** Résultat expliqué d'une règle. cibles contient les sigles en cause ; vide = tout le plan. */
public record Verdict(String codeRegle, StatutVerdict statut, String message, List<String> aVerifier,
                      List<String> cibles) {

    public static Verdict de(String codeRegle, StatutVerdict statut, String message, String... cibles) {
        return new Verdict(codeRegle, statut, message, List.of(), List.of(cibles));
    }

    public boolean estBloquant() {
        return statut == StatutVerdict.BLOQUANTE;
    }

    public boolean concerne(String sigle) {
        return cibles.isEmpty() || cibles.contains(sigle);
    }

    public Verdict avecPrecision(String precision) {
        return new Verdict(codeRegle, statut, message + " " + precision, aVerifier, cibles);
    }
}

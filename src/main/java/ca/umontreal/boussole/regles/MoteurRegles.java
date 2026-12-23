package ca.umontreal.boussole.regles;

import java.util.List;

import org.springframework.stereotype.Component;

/** Applique toutes les règles prévues pour l'opération. Spring injecte toutes les classes Regle. */
@Component
public class MoteurRegles {

    private final List<Regle> regles;

    public MoteurRegles(List<Regle> regles) {
        this.regles = regles;
    }

    public List<Verdict> verifier(ContexteVerification contexte) {
        return regles.stream()
                .filter(r -> r.operations().contains(contexte.operation()))
                .flatMap(r -> r.evaluer(contexte).stream())
                .toList();
    }

    public static boolean estBloquant(List<Verdict> verdicts) {
        return verdicts.stream().anyMatch(Verdict::estBloquant);
    }
}

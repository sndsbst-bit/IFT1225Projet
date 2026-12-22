package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.config.ParametresBoussole;

/** EX-16 : la session ne dépasse pas le plafond de crédits. */
@Component
public class ReglePlafondCredits implements Regle {

    public static final String CODE = "PLAFOND_CREDITS";
    private final int plafond;

    public ReglePlafondCredits(ParametresBoussole parametres) {
        this.plafond = parametres.plafondCredits();
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Set<Operation> operations() {
        return Set.of(Operation.AJOUT_COURS, Operation.CONFIRMATION, Operation.AJOUT_PROJET);
    }

    @Override
    public List<Verdict> evaluer(ContexteVerification contexte) {
        double total = contexte.plan().totalCredits();
        if (total > plafond) {
            return List.of(Verdict.de(CODE, StatutVerdict.BLOQUANTE,
                    "La session atteindrait %s crédits, au-delà du plafond de %d.".formatted(Texte.nombre(total), plafond)));
        }
        return List.of(Verdict.de(CODE, StatutVerdict.RESPECTEE,
                "%s crédits sur un plafond de %d.".formatted(Texte.nombre(total), plafond)));
    }
}

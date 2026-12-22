package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.planifium.SourceCatalogue;

/** EX-03, EX-13 : préalables, évalués par Planifium en trois valeurs (oui, non, inconnu). */
@Component
public class RegleEligibilite implements Regle {

    public static final String CODE = "ELIGIBILITE";
    private final SourceCatalogue source;

    public RegleEligibilite(SourceCatalogue source) {
        this.source = source;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Set<Operation> operations() {
        return Set.of(Operation.AJOUT_COURS, Operation.CONFIRMATION, Operation.INTENTION);
    }

    @Override
    public List<Verdict> evaluer(ContexteVerification contexte) {
        if (contexte.plan().siglesPrevus().isEmpty()) {
            return List.of();
        }
        List<Verdict> verdicts = contexte.verdictsDelegues(source, CODE);
        if (contexte.profil().estVerifie()) {
            return verdicts;
        }
        return verdicts.stream().map(v -> v.avecPrecision("(sur dossier non vérifié)")).toList();
    }
}

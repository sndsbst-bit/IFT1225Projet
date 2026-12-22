package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.config.ParametresBoussole;

/** EX-08 : avertit sous le seuil de temps plein. PlanificationService exige ensuite l'accord de la personne. */
@Component
public class RegleTempsPlein implements Regle {

    public static final String CODE = "TEMPS_PLEIN";
    private final int seuil;
    private final String consequence;

    public RegleTempsPlein(ParametresBoussole parametres) {
        this.seuil = parametres.seuilTempsPlein();
        this.consequence = parametres.consequenceTempsPartiel();
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Set<Operation> operations() {
        return Set.of(Operation.AJOUT_COURS, Operation.RETRAIT, Operation.CONFIRMATION);
    }

    @Override
    public List<Verdict> evaluer(ContexteVerification contexte) {
        double total = contexte.plan().totalCredits();
        if (total < seuil) {
            return List.of(Verdict.de(CODE, StatutVerdict.AVERTISSEMENT,
                    "Il manque %s crédits pour le temps plein (%d). %s"
                            .formatted(Texte.nombre(seuil - total), seuil, consequence)));
        }
        return List.of(Verdict.de(CODE, StatutVerdict.RESPECTEE,
                "Temps plein : %s crédits.".formatted(Texte.nombre(total))));
    }
}

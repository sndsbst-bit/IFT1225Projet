package ca.umontreal.boussole.regles;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.catalogue.Programme;

/** EX-05 : dit si chaque cours compte dans un bloc du programme. N'est jamais bloquante. */
@Component
public class RegleRattachementProgramme implements Regle {

    public static final String CODE = "RATTACHEMENT_PROGRAMME";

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
        Programme programme = contexte.programme();
        String parcours = contexte.profil().getParcours();
        List<Verdict> verdicts = new ArrayList<>();
        for (String sigle : contexte.plan().siglesPrevus()) {
            if (programme == null) {
                verdicts.add(Verdict.de(CODE, StatutVerdict.NON_VERIFIABLE,
                        "Structure du programme indisponible : rattachement de " + sigle + " non vérifiable.", sigle));
            } else if (programme.compteDansProgramme(sigle, parcours)) {
                verdicts.add(Verdict.de(CODE, StatutVerdict.RESPECTEE, sigle + " compte dans le bloc "
                        + programme.blocsContenant(sigle, parcours).getFirst().nom() + ".", sigle));
            } else if (programme.pourraitCompterAuChoix(sigle, parcours)) {
                verdicts.add(Verdict.de(CODE, StatutVerdict.A_VERIFIER, sigle
                        + " pourrait compter comme cours au choix : à confirmer avec la direction de programme.", sigle));
            } else {
                verdicts.add(Verdict.de(CODE, StatutVerdict.AVERTISSEMENT, sigle
                        + " ne compte dans aucun bloc de votre programme. Autorisation du département requise.", sigle));
            }
        }
        return verdicts;
    }
}

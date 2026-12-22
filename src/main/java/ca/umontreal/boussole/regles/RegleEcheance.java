package ca.umontreal.boussole.regles;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.depots.EcheanceRepository;
import ca.umontreal.boussole.echeances.Echeance;
import ca.umontreal.boussole.echeances.TypeEcheance;

/** EX-09 : dates limites. L'horloge est injectée pour que les tests choisissent la date. */
@Component
public class RegleEcheance implements Regle {

    public static final String CODE = "ECHEANCE";
    private final EcheanceRepository echeances;
    private final Clock horloge;

    public RegleEcheance(EcheanceRepository echeances, Clock horloge) {
        this.echeances = echeances;
        this.horloge = horloge;
    }

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Set<Operation> operations() {
        return Set.of(Operation.AJOUT_COURS, Operation.RETRAIT);
    }

    @Override
    public List<Verdict> evaluer(ContexteVerification contexte) {
        String session = contexte.plan().getSession();
        LocalDate aujourdhui = LocalDate.now(horloge);
        Optional<Echeance> modification = echeances.findBySessionAndType(session, TypeEcheance.MODIFICATION_SANS_FRAIS);
        Optional<Echeance> abandon = echeances.findBySessionAndType(session, TypeEcheance.ABANDON_AVEC_FRAIS);
        if (modification.isEmpty() || abandon.isEmpty()) {
            return List.of(Verdict.de(CODE, StatutVerdict.NON_VERIFIABLE,
                    "Aucune date limite connue pour la session " + session + "."));
        }
        if (!modification.get().estDepassee(aujourdhui)) {
            return List.of(Verdict.de(CODE, StatutVerdict.RESPECTEE,
                    "Modification sans frais jusqu'au " + modification.get().getDate() + "."));
        }
        if (contexte.operation() == Operation.AJOUT_COURS) {
            return List.of(Verdict.de(CODE, StatutVerdict.BLOQUANTE, "La date limite de modification ("
                    + modification.get().getDate() + ") est passée. " + modification.get().getConsequence()));
        }
        if (!abandon.get().estDepassee(aujourdhui)) {
            return List.of(Verdict.de(CODE, StatutVerdict.AVERTISSEMENT, "Abandon possible jusqu'au "
                    + abandon.get().getDate() + ". " + abandon.get().getConsequence()));
        }
        return List.of(Verdict.de(CODE, StatutVerdict.BLOQUANTE,
                "La date limite d'abandon (" + abandon.get().getDate() + ") est passée : le cours reste au dossier."));
    }
}

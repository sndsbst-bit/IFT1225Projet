package ca.umontreal.boussole.regles;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.catalogue.Section;

/** EX-07 pour un cours : avertissement daté, jamais un refus, car les places de Planifium sont un instantané. */
@Component
public class RegleCapaciteCours implements Regle {

    public static final String CODE = "CAPACITE_COURS";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Set<Operation> operations() {
        return Set.of(Operation.AJOUT_COURS, Operation.CONFIRMATION);
    }

    @Override
    public List<Verdict> evaluer(ContexteVerification contexte) {
        List<Verdict> verdicts = new ArrayList<>();
        for (String sigle : contexte.plan().siglesPrevus()) {
            Section section = contexte.sectionChoisie(sigle);
            if (section != null && section.estComplete()) {
                verdicts.add(Verdict.de(CODE, StatutVerdict.AVERTISSEMENT,
                        "%s est complet selon les données du %s.%s".formatted(sigle, section.misAJourLe(),
                                memeBloc(sigle, contexte)), sigle));
            }
        }
        return verdicts;
    }

    private String memeBloc(String sigle, ContexteVerification contexte) {
        if (contexte.programme() == null) {
            return "";
        }
        List<String> autres = contexte.programme().blocsContenant(sigle, contexte.profil().getParcours()).stream()
                .flatMap(b -> b.sigles().stream())
                .filter(s -> !s.equals(sigle) && !contexte.profil().aReussi(s) && !contexte.plan().contientCours(s))
                .limit(5)
                .toList();
        return autres.isEmpty() ? "" : " Autres cours du même bloc : " + String.join(", ", autres) + ".";
    }
}

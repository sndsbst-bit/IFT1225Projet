package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.Section;
import ca.umontreal.boussole.planifium.SourceCatalogue;

/** EX-04 : conflits détectés par Planifium. La règle ajoute les autres sections possibles. */
@Component
public class RegleConflitHoraire implements Regle {

    public static final String CODE = "CONFLIT_HORAIRE";
    private final SourceCatalogue source;

    public RegleConflitHoraire(SourceCatalogue source) {
        this.source = source;
    }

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
        if (contexte.plan().siglesPrevus().isEmpty()) {
            return List.of();
        }
        return contexte.verdictsDelegues(source, CODE).stream()
                .map(v -> v.estBloquant() ? v.avecPrecision(autresSections(v, contexte)) : v)
                .toList();
    }

    private String autresSections(Verdict conflit, ContexteVerification contexte) {
        String propositions = conflit.cibles().stream()
                .map(sigle -> sectionsSansConflit(sigle, contexte))
                .filter(t -> !t.isEmpty())
                .collect(Collectors.joining(" ; "));
        return propositions.isEmpty() ? "Aucune autre section sans conflit."
                : "Sections sans conflit : " + propositions + ".";
    }

    private String sectionsSansConflit(String sigle, ContexteVerification contexte) {
        Cours cours = contexte.cours().get(sigle);
        if (cours == null) {
            return "";
        }
        List<Section> autres = contexte.plan().siglesPrevus().stream()
                .filter(s -> !s.equals(sigle))
                .map(contexte::sectionChoisie)
                .filter(s -> s != null)
                .toList();
        String noms = cours.sectionsPour(contexte.plan().getSession()).stream()
                .filter(s -> !contexte.plan().sectionsChoisies().contains(s.id()))
                .filter(s -> autres.stream().noneMatch(s::chevauche))
                .map(Section::nom)
                .collect(Collectors.joining(", "));
        return noms.isEmpty() ? "" : sigle + " " + noms;
    }
}

package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.catalogue.Section;
import ca.umontreal.boussole.planification.PlanDeSession;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.profil.ProfilEtudiant;

/**
 * Tout ce dont les règles ont besoin pour évaluer une opération.
 * programme est null si le catalogue est indisponible ; offreVisee ne sert qu'aux demandes.
 */
public class ContexteVerification {

    private final Operation operation;
    private final PlanDeSession plan;
    private final ProfilEtudiant profil;
    private final Programme programme;
    private final Map<String, Cours> cours;
    private final Set<String> planifiesAvant;
    private final OffreEncadree offreVisee;
    private List<Verdict> reponsePlanifium;

    public ContexteVerification(Operation operation, PlanDeSession plan, ProfilEtudiant profil, Programme programme,
                                Map<String, Cours> cours, Set<String> planifiesAvant, OffreEncadree offreVisee) {
        this.operation = operation;
        this.plan = plan;
        this.profil = profil;
        this.programme = programme;
        this.cours = cours;
        this.planifiesAvant = planifiesAvant;
        this.offreVisee = offreVisee;
    }

    public static ContexteVerification pourOffre(Operation operation, PlanDeSession plan, ProfilEtudiant profil,
                                                 OffreEncadree offre) {
        return new ContexteVerification(operation, plan, profil, null, Map.of(), Set.of(), offre);
    }

    /** Deux règles délèguent au même appel de Planifium : il n'est fait qu'une fois par vérification. */
    public List<Verdict> verdictsDelegues(SourceCatalogue source, String codeRegle) {
        if (reponsePlanifium == null) {
            Set<String> reussis = new TreeSet<>(profil.siglesReussis());
            reussis.addAll(planifiesAvant);
            reponsePlanifium = source.verifierPlan(plan.getSession(), plan.siglesPrevus(), plan.sectionsChoisies(),
                    reussis, profil.getProgrammeId());
        }
        return reponsePlanifium.stream().filter(v -> v.codeRegle().equals(codeRegle)).toList();
    }

    /** Section choisie pour un cours du plan, ou null. */
    public Section sectionChoisie(String sigle) {
        Cours c = cours.get(sigle);
        if (c == null) {
            return null;
        }
        return c.sections().stream().filter(s -> plan.sectionsChoisies().contains(s.id())).findFirst().orElse(null);
    }

    public Operation operation() { return operation; }
    public PlanDeSession plan() { return plan; }
    public ProfilEtudiant profil() { return profil; }
    public Programme programme() { return programme; }
    public Map<String, Cours> cours() { return cours; }
    public OffreEncadree offreVisee() { return offreVisee; }
}

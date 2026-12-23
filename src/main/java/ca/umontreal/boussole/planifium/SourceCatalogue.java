package ca.umontreal.boussole.planifium;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.regles.Verdict;

/** Ce que Boussole attend d'un catalogue de cours. Seul PlanifiumAdapter connaît le format de Planifium. */
public interface SourceCatalogue {

    /** Recherche libre. Lève SourceIndisponibleException si la source se tait et qu'aucune copie n'existe. */
    List<Cours> rechercherCours(String texte, String session);

    /** Cours demandés par sigle. Un sigle inconnu de la source est absent de la liste. */
    List<Cours> chercherCours(Collection<String> sigles, String session);

    Programme lireProgramme(String id);

    /** Ne lève jamais d'exception de panne : les règles déléguées deviennent NON_VERIFIABLE. */
    List<Verdict> verifierPlan(String session, List<String> sigles, List<String> sections,
                               Set<String> reussis, String programmeId);
}

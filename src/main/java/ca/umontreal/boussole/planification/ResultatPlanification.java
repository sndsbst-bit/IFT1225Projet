package ca.umontreal.boussole.planification;

import java.util.List;

import ca.umontreal.boussole.regles.Verdict;

/** applique dit si le plan conservé a changé ; les verdicts expliquent pourquoi. */
public record ResultatPlanification(PlanDeSession plan, boolean applique, List<Verdict> verdicts) {
}

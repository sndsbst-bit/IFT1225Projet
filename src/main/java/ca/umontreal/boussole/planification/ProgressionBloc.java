package ca.umontreal.boussole.planification;

import ca.umontreal.boussole.catalogue.TypeBloc;

/** EX-01 : minimum sûr et maximum possible, en crédits, pour un type de bloc. */
public record ProgressionBloc(TypeBloc type, double requis, double minimumSur, double maximumPossible) {
}

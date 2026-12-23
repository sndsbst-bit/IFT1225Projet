package ca.umontreal.boussole.demandes;

import java.util.List;

import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.regles.Verdict;

/** demande est null quand une règle bloque ; equivalentes propose alors d'autres offres ouvertes. */
public record ResultatDemande(Demande demande, List<Verdict> verdicts, List<OffreEncadree> equivalentes) {
}

package ca.umontreal.boussole.synchro;

import java.util.List;

import ca.umontreal.boussole.profil.CoursReussi;

/** Contenu validé d'un relevé : seulement les cours réussis. */
public record DossierImporte(String matricule, String programmeId, List<CoursReussi> coursReussis) {
}

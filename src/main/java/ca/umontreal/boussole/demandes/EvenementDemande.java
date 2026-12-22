package ca.umontreal.boussole.demandes;

import java.time.LocalDate;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Une ligne de l'historique : l'état atteint, quand et pourquoi. */
@Embeddable
public record EvenementDemande(LocalDate date, @Enumerated(EnumType.STRING) EtatDemande etat, String note) {
}

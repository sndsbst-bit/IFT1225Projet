package ca.umontreal.boussole.demandes;

import java.time.LocalDateTime;

/** Calculé à chaque consultation, jamais saisi. Ne contient aucun nom (EX-11). delaiHabituelJours est null sous 3 réponses. */
public record IndicateurDisponibilite(int placesRestantes, long demandesEnAttente, Integer delaiHabituelJours,
                                      int demandesTraiteesBase, LocalDateTime calculeLe) {
}

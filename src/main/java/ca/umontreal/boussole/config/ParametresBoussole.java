package ca.umontreal.boussole.config;

import java.time.LocalDate;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.echeances.TypeEcheance;

/** Section « boussole » de application.yml. */
@ConfigurationProperties("boussole")
public record ParametresBoussole(int plafondCredits, int seuilTempsPlein, String consequenceTempsPartiel,
                                 int prolongationRelanceJours, String sessionParDefaut, String programmeParDefaut,
                                 String parcoursParDefaut, Planifium planifium, Demo demo,
                                 List<DateLimite> calendrier, List<Appelant> comptes) {

    public record Planifium(String urlBase, int delaiMaxMs) {
    }

    /** dateInitiale fixe la date de départ de l'horloge ; null = date réelle. */
    public record Demo(boolean active, LocalDate dateInitiale) {
    }

    public record DateLimite(TypeEcheance type, String session, LocalDate date, String consequence) {
    }
}

package ca.umontreal.boussole.catalogue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public record Rencontre(String type, DayOfWeek jour, LocalTime debut, LocalTime fin, String mode,
                        LocalDate dateDebut, LocalDate dateFin) {

    public boolean chevauche(Rencontre autre) {
        return jour == autre.jour
                && debut.isBefore(autre.fin) && autre.debut.isBefore(fin)
                && !dateDebut.isAfter(autre.dateFin) && !autre.dateDebut.isAfter(dateFin);
    }
}

package ca.umontreal.boussole.echeances;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

@Entity
public class Echeance {

    /** « session-type » : réimporter le calendrier met la date à jour au lieu de créer un doublon. */
    @Id
    private String id;
    @Enumerated(EnumType.STRING)
    private TypeEcheance type;
    private String session;
    private LocalDate date;
    private String consequence;

    protected Echeance() {
    }

    public Echeance(TypeEcheance type, String session, LocalDate date, String consequence) {
        this.id = session + "-" + type;
        this.type = type;
        this.session = session;
        this.date = date;
        this.consequence = consequence;
    }

    public boolean estDepassee(LocalDate aujourdhui) {
        return aujourdhui.isAfter(date);
    }

    public long joursAvant(LocalDate aujourdhui) {
        return ChronoUnit.DAYS.between(aujourdhui, date);
    }

    public String getId() { return id; }
    public TypeEcheance getType() { return type; }
    public String getSession() { return session; }
    public LocalDate getDate() { return date; }
    public String getConsequence() { return consequence; }
}

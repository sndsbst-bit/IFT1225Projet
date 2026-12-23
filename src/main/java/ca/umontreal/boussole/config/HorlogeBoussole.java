package ca.umontreal.boussole.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.stereotype.Component;

/** Horloge injectée partout. En démonstration, elle part d'une date choisie et avance sur demande. */
@Component
public class HorlogeBoussole extends Clock {

    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");

    private final Clock reelle = Clock.system(MONTREAL);
    private final Duration decalageInitial;
    private volatile Duration decalage;

    public HorlogeBoussole(ParametresBoussole parametres) {
        LocalDate depart = parametres.demo().active() ? parametres.demo().dateInitiale() : null;
        LocalDate reel = LocalDate.now(reelle);
        this.decalageInitial = depart == null ? Duration.ZERO : Duration.ofDays(depart.toEpochDay() - reel.toEpochDay());
        this.decalage = decalageInitial;
    }

    public void avancer(int jours) {
        decalage = decalage.plusDays(jours);
    }

    public void reinitialiser() {
        decalage = decalageInitial;
    }

    @Override
    public ZoneId getZone() {
        return MONTREAL;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.offset(reelle.withZone(zone), decalage);
    }

    @Override
    public Instant instant() {
        return reelle.instant().plus(decalage);
    }
}

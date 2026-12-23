package ca.umontreal.boussole.calendrier;

import java.util.List;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.config.ParametresBoussole;
import ca.umontreal.boussole.echeances.Echeance;

/** Lit les dates limites dans la configuration (remplace le flux iCal du calendrier universitaire). */
@Component
public class CalendrierAdapter {

    private final ParametresBoussole parametres;

    public CalendrierAdapter(ParametresBoussole parametres) {
        this.parametres = parametres;
    }

    public List<Echeance> lireEcheances() {
        return parametres.calendrier().stream()
                .map(d -> new Echeance(d.type(), d.session(), d.date(), d.consequence())).toList();
    }
}

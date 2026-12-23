package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.catalogue.OffreEncadree;

/** EX-07 pour une offre encadrée : refus ferme, sauf dérogation. Boussole est la source de ces places. */
@Component
public class RegleCapaciteOffre implements Regle {

    public static final String CODE = "CAPACITE_OFFRE";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Set<Operation> operations() {
        return Set.of(Operation.DEMANDE);
    }

    @Override
    public List<Verdict> evaluer(ContexteVerification contexte) {
        OffreEncadree offre = contexte.offreVisee();
        if (offre.placesRestantes() > 0) {
            return List.of(Verdict.de(CODE, StatutVerdict.RESPECTEE, offre.placesRestantes() + " place(s) restante(s)."));
        }
        if (offre.aDerogation(contexte.profil().getId())) {
            return List.of(Verdict.de(CODE, StatutVerdict.AVERTISSEMENT, "Offre pleine : demande permise par dérogation."));
        }
        return List.of(Verdict.de(CODE, StatutVerdict.BLOQUANTE,
                "Toutes les places de « %s » sont prises (%d sur %d).".formatted(offre.getTitre(),
                        offre.getPlacesPrises(), offre.getCapacite())));
    }
}

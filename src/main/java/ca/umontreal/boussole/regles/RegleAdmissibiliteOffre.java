package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.profil.ProfilEtudiant;

/** EX-12 : crédits acquis exigés par l'offre. */
@Component
public class RegleAdmissibiliteOffre implements Regle {

    public static final String CODE = "ADMISSIBILITE_OFFRE";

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
        ProfilEtudiant profil = contexte.profil();
        String detail = "%d crédits requis, %s acquis%s.".formatted(offre.getCreditsMinimum(),
                Texte.nombre(profil.getCreditsAcquis()), profil.estVerifie() ? "" : " (sur dossier non vérifié)");
        return List.of(Verdict.de(CODE,
                offre.estAdmissible(profil) ? StatutVerdict.RESPECTEE : StatutVerdict.BLOQUANTE, detail));
    }
}

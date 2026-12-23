package ca.umontreal.boussole.catalogue;

import java.time.LocalDateTime;
import java.util.List;

/** avertissement est null si tout va bien ; sinon il dit pourquoi la liste est vide ou datée. */
public record ResultatRecherche(List<Cours> cours, List<OffreEncadree> offres, LocalDateTime donneesDatees,
                                String avertissement) {
}

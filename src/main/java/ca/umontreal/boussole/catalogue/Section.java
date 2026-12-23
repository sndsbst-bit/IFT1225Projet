package ca.umontreal.boussole.catalogue;

import java.time.LocalDate;
import java.util.List;

/** Une section d'un cours. Les places sont un instantané daté par misAJourLe. */
public record Section(String id, String nom, String session, Integer capacite, Integer inscrits,
                      boolean synthetique, LocalDate misAJourLe, List<Rencontre> rencontres) {

    /** null quand la capacité est inconnue (section synthétique). */
    public Integer placesRestantes() {
        return synthetique || capacite == null || inscrits == null ? null : Math.max(0, capacite - inscrits);
    }

    public boolean estComplete() {
        // Un stage a parfois une capacité publiée de 0 : ce n'est pas une section pleine.
        return capacite != null && capacite > 0 && Integer.valueOf(0).equals(placesRestantes());
    }

    public boolean chevauche(Section autre) {
        return rencontres.stream().anyMatch(a -> autre.rencontres.stream().anyMatch(a::chevauche));
    }
}

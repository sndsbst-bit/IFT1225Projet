package ca.umontreal.boussole.catalogue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** Cours lu dans Planifium. recupereLe date la copie ; copieDeSecours dit que Planifium n'a pas répondu. */
public record Cours(String sigle, String titre, double credits, String description,
                    Set<Saison> saisonsHabituelles, Exigence exigence, StatutAnalyse statutAnalyse,
                    List<Section> sections, LocalDateTime recupereLe, boolean copieDeSecours) {

    /** Crédits supposés quand ni Planifium ni le cache ne connaissent le cours. */
    public static final double CREDITS_SUPPOSES = 3;

    /** Cours dont on ne connaît que le sigle : catalogue indisponible et aucune copie. */
    public static Cours nonVerifiable(String sigle) {
        return new Cours(sigle, "Titre non disponible", CREDITS_SUPPOSES, "", Set.of(), null,
                StatutAnalyse.AUCUNE, List.of(), null, true);
    }

    public boolean estConnu() {
        return recupereLe != null;
    }

    public List<Section> sectionsPour(String session) {
        return sections.stream().filter(s -> s.session().equals(session)).toList();
    }

    public boolean estHabituellementOffertA(Saison saison) {
        return saisonsHabituelles.contains(saison);
    }
}

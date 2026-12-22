package ca.umontreal.boussole.catalogue;

import java.time.LocalDateTime;
import java.util.List;

public record Programme(String id, String nom, List<Segment> segments, List<Parcours> parcours,
                        LocalDateTime recupereLe) {

    /** Blocs du parcours suivi. Sans parcours connu, tous les blocs du programme. */
    public List<Bloc> blocs(String titreParcours) {
        Parcours choisi = parcours.stream()
                .filter(p -> p.titre() != null && p.titre().equalsIgnoreCase(titreParcours))
                .findFirst().orElse(null);
        return segments.stream()
                .filter(s -> choisi == null || choisi.inclut(s.id()))
                .flatMap(s -> s.blocs().stream())
                .toList();
    }

    public List<Bloc> blocsContenant(String sigle, String titreParcours) {
        return blocs(titreParcours).stream().filter(b -> b.accepte(sigle)).toList();
    }

    public boolean compteDansProgramme(String sigle, String titreParcours) {
        return !blocsContenant(sigle, titreParcours).isEmpty();
    }

    public boolean pourraitCompterAuChoix(String sigle, String titreParcours) {
        return blocs(titreParcours).stream().anyMatch(b -> b.pourraitAccepter(sigle));
    }
}

package ca.umontreal.boussole.catalogue;

import java.util.List;

public record Parcours(String titre, String type, List<String> segments) {

    /** Les identifiants varient (« 01 », « segment 01 ») : on compare seulement le numéro. */
    public boolean inclut(String segmentId) {
        String numero = segmentId.replaceAll("\\D", "");
        return segments.stream().anyMatch(s -> s.replaceAll("\\D", "").equals(numero));
    }
}

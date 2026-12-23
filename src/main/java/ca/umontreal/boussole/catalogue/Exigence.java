package ca.umontreal.boussole.catalogue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Arbre des préalables d'un cours (patron Composite). Il sert à afficher les conditions ;
 * leur évaluation reste déléguée à Planifium, qui connaît les équivalences.
 */
public sealed interface Exigence {

    Set<String> siglesMentionnes();

    List<String> textesAVerifier();

    String enTexte();

    record ExigenceCours(String sigle) implements Exigence {
        public Set<String> siglesMentionnes() { return Set.of(sigle); }
        public List<String> textesAVerifier() { return List.of(); }
        public String enTexte() { return sigle; }
    }

    record ExigenceCredits(int min, String portee) implements Exigence {
        public Set<String> siglesMentionnes() { return Set.of(); }
        public List<String> textesAVerifier() { return List.of(); }
        public String enTexte() { return min + " crédits" + (portee.isBlank() ? "" : " (" + portee + ")"); }
    }

    record ExigenceManuelle(String texte) implements Exigence {
        public Set<String> siglesMentionnes() { return Set.of(); }
        public List<String> textesAVerifier() { return List.of(texte); }
        public String enTexte() { return texte; }
    }

    /** Partie commune de « toutes », « une parmi » et « au moins n ». */
    sealed interface ExigenceCombinee extends Exigence {
        List<Exigence> items();

        default Set<String> siglesMentionnes() {
            return items().stream().flatMap(e -> e.siglesMentionnes().stream()).collect(Collectors.toSet());
        }

        default List<String> textesAVerifier() {
            return items().stream().flatMap(e -> e.textesAVerifier().stream()).toList();
        }

        default String joindre(String separateur) {
            return items().stream()
                    .map(e -> e instanceof ExigenceCombinee ? "(" + e.enTexte() + ")" : e.enTexte())
                    .collect(Collectors.joining(separateur));
        }
    }

    record ExigenceToutes(List<Exigence> items) implements ExigenceCombinee {
        public String enTexte() { return joindre(" et "); }
    }

    record ExigenceUneParmi(List<Exigence> items) implements ExigenceCombinee {
        public String enTexte() { return joindre(" ou "); }
    }

    record ExigenceAuMoins(int nombre, List<Exigence> items) implements ExigenceCombinee {
        public String enTexte() { return "au moins " + nombre + " parmi " + joindre(", "); }
    }
}

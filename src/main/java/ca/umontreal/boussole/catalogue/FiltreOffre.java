package ca.umontreal.boussole.catalogue;

import java.util.Set;

public record FiltreOffre(String texte, Set<TypeOffre> types, String domaine, String session,
                          boolean admissiblesSeulement, boolean avecCours) {
}

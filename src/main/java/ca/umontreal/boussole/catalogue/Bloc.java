package ca.umontreal.boussole.catalogue;

import java.util.List;

public record Bloc(String id, String nom, TypeBloc type, double creditsMin, double creditsMax, List<String> sigles) {

    /** Vrai seulement si le bloc nomme ce cours. */
    public boolean accepte(String sigle) {
        return sigles.contains(sigle);
    }

    /**
     * Un bloc « Choix » de Planifium a une liste vide : il est ouvert à tout le catalogue,
     * sauf aux cours IFT. On ne peut donc pas affirmer qu'un cours y compte, seulement que c'est possible.
     */
    public boolean pourraitAccepter(String sigle) {
        return type == TypeBloc.CHOIX && sigles.isEmpty() && !sigle.startsWith("IFT");
    }
}

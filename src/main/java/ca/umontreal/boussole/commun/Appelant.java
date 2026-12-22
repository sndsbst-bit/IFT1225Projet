package ca.umontreal.boussole.commun;

/** Personne qui fait la requête. Les services l'utilisent pour appliquer les règles de droits. */
public record Appelant(String id, String nom, Role role, String matricule) {

    public void exiger(Role attendu) {
        if (role != attendu) {
            throw new AccesRefuseException("Cette action est réservée au rôle " + attendu + ".");
        }
    }
}

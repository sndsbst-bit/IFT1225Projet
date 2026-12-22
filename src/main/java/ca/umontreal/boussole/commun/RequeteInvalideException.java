package ca.umontreal.boussole.commun;

/** Donnée d'entrée inutilisable (HTTP 400). */
public class RequeteInvalideException extends RuntimeException {
    public RequeteInvalideException(String message) {
        super(message);
    }
}

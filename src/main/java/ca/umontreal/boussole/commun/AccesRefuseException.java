package ca.umontreal.boussole.commun;

/** L'appelant est connu mais n'a pas le droit de faire cette action (HTTP 403). */
public class AccesRefuseException extends RuntimeException {
    public AccesRefuseException(String message) {
        super(message);
    }
}

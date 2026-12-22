package ca.umontreal.boussole.commun;

/** Action refusée à cause de l'état actuel de l'objet (HTTP 409). */
public class TransitionInterditeException extends RuntimeException {
    public TransitionInterditeException(String message) {
        super(message);
    }
}

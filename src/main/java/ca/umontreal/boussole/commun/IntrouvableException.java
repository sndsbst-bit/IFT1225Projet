package ca.umontreal.boussole.commun;

/** Ressource demandée absente (HTTP 404). */
public class IntrouvableException extends RuntimeException {
    public IntrouvableException(String message) {
        super(message);
    }
}

package ca.umontreal.boussole.planifium;

/** La source externe ne répond pas, et aucune copie locale ne peut la remplacer (HTTP 503). */
public class SourceIndisponibleException extends RuntimeException {
    public SourceIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}

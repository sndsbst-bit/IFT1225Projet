package ca.umontreal.boussole.web;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.IntrouvableException;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;

/** Une seule correspondance entre les erreurs métier et les codes HTTP. */
@RestControllerAdvice
public class GestionErreurs {

    public record Erreur(String message) {
    }

    @ExceptionHandler(RequeteInvalideException.class)
    ResponseEntity<Erreur> invalide(RequeteInvalideException e) {
        return reponse(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    ResponseEntity<Erreur> malFormee(Exception e) {
        return reponse(HttpStatus.BAD_REQUEST, "Requête mal formée.");
    }

    @ExceptionHandler(Comptes.NonIdentifieException.class)
    ResponseEntity<Erreur> nonIdentifie(Comptes.NonIdentifieException e) {
        return reponse(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(AccesRefuseException.class)
    ResponseEntity<Erreur> refuse(AccesRefuseException e) {
        return reponse(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(IntrouvableException.class)
    ResponseEntity<Erreur> introuvable(IntrouvableException e) {
        return reponse(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(TransitionInterditeException.class)
    ResponseEntity<Erreur> conflit(TransitionInterditeException e) {
        return reponse(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    ResponseEntity<Erreur> concurrence(Exception e) {
        return reponse(HttpStatus.CONFLICT, "Les données viennent de changer. Rechargez la page et réessayez.");
    }

    @ExceptionHandler(SourceIndisponibleException.class)
    ResponseEntity<Erreur> source(SourceIndisponibleException e) {
        return reponse(HttpStatus.SERVICE_UNAVAILABLE,
                e.getMessage() + " Aucune copie locale n'est disponible : réessayez plus tard.");
    }

    private static ResponseEntity<Erreur> reponse(HttpStatus statut, String message) {
        return ResponseEntity.status(statut).body(new Erreur(message));
    }
}

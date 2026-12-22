package ca.umontreal.boussole.web;

import java.util.List;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.config.ParametresBoussole;

/** Comptes de démonstration (remplacent l'authentification UdeM). */
@Component
public class Comptes {

    public static final String ENTETE = "X-Compte";

    private final List<Appelant> comptes;

    public Comptes(ParametresBoussole parametres) {
        this.comptes = parametres.comptes();
    }

    public List<Appelant> tous() {
        return comptes;
    }

    public Appelant identifier(String id) {
        return comptes.stream().filter(c -> c.id().equals(id)).findFirst()
                .orElseThrow(NonIdentifieException::new);
    }

    /** Aucun compte valide dans la requête (HTTP 401). */
    public static class NonIdentifieException extends RuntimeException {
        public NonIdentifieException() {
            super("Identifiez-vous : l'en-tête " + ENTETE + " est absent ou inconnu.");
        }
    }
}

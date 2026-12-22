package ca.umontreal.boussole.web;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.planification.PlanDeSession;
import ca.umontreal.boussole.planification.PlanificationService;
import ca.umontreal.boussole.planification.ResultatPlanification;
import ca.umontreal.boussole.web.Vues.PlanVue;
import ca.umontreal.boussole.web.Vues.ResultatPlanVue;

/** Un changement refusé par une règle répond 422 avec les verdicts ; le plan renvoyé est alors inchangé. */
@RestController
@RequestMapping("/api/plans")
public class ControleurPlan {

    private final PlanificationService planification;

    public ControleurPlan(PlanificationService planification) {
        this.planification = planification;
    }

    @GetMapping
    public PlanVue lire(Appelant appelant, @RequestParam String session) {
        return vue(appelant, planification.planPour(appelant, session));
    }

    /** Un cours (sigle, sectionId) ou une activité (offreId). */
    public record NouvelElement(String sigle, String sectionId, UUID offreId) {
    }

    @PostMapping("/{planId}/elements")
    public ResponseEntity<?> ajouter(Appelant appelant, @PathVariable UUID planId, @RequestBody NouvelElement e) {
        if (e.offreId() != null) {
            return ResponseEntity.ok(vue(appelant, planification.ajouterActivite(appelant, planId, e.offreId())));
        }
        if (e.sigle() == null) {
            throw new RequeteInvalideException("Indiquez un cours ou une activité.");
        }
        return reponse(appelant, planification.ajouterCours(appelant, planId, e.sigle(), e.sectionId()));
    }

    @DeleteMapping("/{planId}/elements/{elementId}")
    public ResponseEntity<ResultatPlanVue> retirer(Appelant appelant, @PathVariable UUID planId,
                                                   @PathVariable UUID elementId,
                                                   @RequestParam(defaultValue = "false") boolean consequenceAcceptee) {
        return reponse(appelant, planification.retirerElement(appelant, planId, elementId, consequenceAcceptee));
    }

    public record Confirmation(boolean consequenceAcceptee) {
    }

    @PostMapping("/{planId}/confirmation")
    public ResponseEntity<ResultatPlanVue> confirmer(Appelant appelant, @PathVariable UUID planId,
                                                     @RequestBody Confirmation c) {
        return reponse(appelant, planification.confirmerPlan(appelant, planId, c.consequenceAcceptee()));
    }

    public record Intention(String session, String sigle) {
    }

    @PostMapping("/intentions")
    public ResponseEntity<ResultatPlanVue> projeter(Appelant appelant, @RequestBody Intention i) {
        return reponse(appelant, planification.projeterIntention(appelant, i.session(), i.sigle()));
    }

    private ResponseEntity<ResultatPlanVue> reponse(Appelant appelant, ResultatPlanification r) {
        return ResponseEntity.status(r.applique() ? HttpStatus.OK : HttpStatus.UNPROCESSABLE_ENTITY)
                .body(new ResultatPlanVue(r.applique(), r.verdicts(), vue(appelant, r.plan())));
    }

    private PlanVue vue(Appelant appelant, PlanDeSession plan) {
        return PlanVue.de(plan, planification.calculerProgression(appelant, plan.getSession()));
    }
}

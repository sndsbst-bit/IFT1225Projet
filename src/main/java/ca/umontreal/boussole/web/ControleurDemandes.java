package ca.umontreal.boussole.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ca.umontreal.boussole.catalogue.CatalogueService;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.demandes.Demande;
import ca.umontreal.boussole.demandes.DemandeService;
import ca.umontreal.boussole.demandes.ResultatDemande;
import ca.umontreal.boussole.web.Vues.DemandeVue;
import ca.umontreal.boussole.web.Vues.EntenteVue;
import ca.umontreal.boussole.web.Vues.OffreVue;
import ca.umontreal.boussole.web.Vues.ResultatDemandeVue;

@RestController
@RequestMapping("/api")
public class ControleurDemandes {

    private final DemandeService demandes;
    private final CatalogueService catalogue;
    private final Clock horloge;

    public ControleurDemandes(DemandeService demandes, CatalogueService catalogue, Clock horloge) {
        this.demandes = demandes;
        this.catalogue = catalogue;
        this.horloge = horloge;
    }

    @GetMapping("/demandes")
    public List<DemandeVue> lister(Appelant appelant) {
        return demandes.demandesVisiblesPar(appelant).stream().map(this::vue).toList();
    }

    public record NouvelleDemande(UUID offreId, String message) {
    }

    @PostMapping("/demandes")
    public ResponseEntity<ResultatDemandeVue> envoyer(Appelant appelant, @RequestBody NouvelleDemande n) {
        return reponse(demandes.envoyer(appelant, n.offreId(), n.message()));
    }

    @PostMapping("/demandes/{id}/relance")
    public DemandeVue relancer(Appelant appelant, @PathVariable UUID id) {
        return vue(demandes.relancer(appelant, id));
    }

    public record Redirection(UUID offreId) {
    }

    @PostMapping("/demandes/{id}/redirection")
    public ResponseEntity<ResultatDemandeVue> rediriger(Appelant appelant, @PathVariable UUID id,
                                                        @RequestBody Redirection r) {
        return reponse(demandes.rediriger(appelant, id, r.offreId()));
    }

    public record Reponse(boolean accepte, String motif) {
    }

    @PostMapping("/demandes/{id}/reponse")
    public DemandeVue repondre(Appelant appelant, @PathVariable UUID id, @RequestBody Reponse r) {
        return vue(demandes.repondre(appelant, id, r.accepte(), r.motif()));
    }

    public record NouvelleEntente(String sujet) {
    }

    @PostMapping("/demandes/{id}/entente")
    public EntenteVue proposer(Appelant appelant, @PathVariable UUID id, @RequestBody NouvelleEntente n) {
        return EntenteVue.de(demandes.proposerEntente(appelant, id, n.sujet()));
    }

    @PostMapping("/ententes/{id}/soumission")
    public EntenteVue soumettre(Appelant appelant, @PathVariable UUID id) {
        return EntenteVue.de(demandes.soumettreEntente(appelant, id));
    }

    @PostMapping("/ententes/{id}/decision")
    public EntenteVue decider(Appelant appelant, @PathVariable UUID id, @RequestBody Reponse r) {
        return EntenteVue.de(demandes.deciderEntente(appelant, id, r.accepte(), r.motif()));
    }

    public record Derogation(String etudiantId) {
    }

    @PostMapping("/offres/{id}/derogations")
    public ResponseEntity<Void> deroger(Appelant appelant, @PathVariable UUID id, @RequestBody Derogation d) {
        demandes.accorderDerogation(appelant, id, d.etudiantId());
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<ResultatDemandeVue> reponse(ResultatDemande r) {
        return ResponseEntity.status(r.demande() == null ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.CREATED)
                .body(new ResultatDemandeVue(r.demande() == null ? null : vue(r.demande()), r.verdicts(),
                        r.equivalentes().stream().map(o -> OffreVue.de(o, demandes.indicateur(o.getId()))).toList()));
    }

    private DemandeVue vue(Demande d) {
        return DemandeVue.de(d, catalogue.offre(d.getOffreId()), demandes.ententeDe(d.getId()), LocalDate.now(horloge));
    }
}

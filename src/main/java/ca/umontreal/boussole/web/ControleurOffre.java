package ca.umontreal.boussole.web;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ca.umontreal.boussole.catalogue.CatalogueService;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.FiltreOffre;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.Programme;
import ca.umontreal.boussole.catalogue.ResultatRecherche;
import ca.umontreal.boussole.catalogue.TypeOffre;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.commun.Role;
import ca.umontreal.boussole.demandes.DemandeService;
import ca.umontreal.boussole.profil.ProfilEtudiant;
import ca.umontreal.boussole.profil.ProfilService;
import ca.umontreal.boussole.web.Vues.CoursVue;
import ca.umontreal.boussole.web.Vues.OffreVue;
import ca.umontreal.boussole.web.Vues.RechercheVue;
import ca.umontreal.boussole.web.Vues.RepereVue;

@RestController
@RequestMapping("/api")
public class ControleurOffre {

    private final CatalogueService catalogue;
    private final ProfilService profils;
    private final DemandeService demandes;

    public ControleurOffre(CatalogueService catalogue, ProfilService profils, DemandeService demandes) {
        this.catalogue = catalogue;
        this.profils = profils;
        this.demandes = demandes;
    }

    @GetMapping("/offre")
    public RechercheVue rechercher(Appelant appelant, @RequestParam String session,
                                   @RequestParam(defaultValue = "") String texte,
                                   @RequestParam(defaultValue = "") Set<TypeOffre> types,
                                   @RequestParam(defaultValue = "") String domaine,
                                   @RequestParam(defaultValue = "false") boolean admissibles,
                                   @RequestParam(defaultValue = "true") boolean cours) {
        ProfilEtudiant profil = profilDe(appelant);
        ResultatRecherche r = catalogue.rechercher(
                new FiltreOffre(texte, types, domaine, session, admissibles, cours), profil);
        Programme programme = r.cours().isEmpty() || profil == null ? null : catalogue.programme(profil.getProgrammeId());
        return new RechercheVue(r.cours().stream().map(c -> CoursVue.de(c, session, programme, profil)).toList(),
                r.offres().stream().map(this::vue).toList(), r.donneesDatees(), r.avertissement());
    }

    @GetMapping("/cours/{sigle}")
    public CoursVue cours(Appelant appelant, @PathVariable String sigle, @RequestParam String session) {
        ProfilEtudiant profil = profilDe(appelant);
        Cours cours = catalogue.cours(sigle, session);
        return CoursVue.de(cours, session, profil == null ? null : catalogue.programme(profil.getProgrammeId()), profil);
    }

    @GetMapping("/offres/miennes")
    public List<OffreVue> miennes(Appelant appelant) {
        return catalogue.offresDe(appelant).stream().map(this::vue).toList();
    }

    public record NouvelleOffre(TypeOffre type, String titre, String domaine, String session, double credits,
                                int capacite, int creditsMinimum, int delaiReponseJours, boolean organisationExterne) {
    }

    @PostMapping("/offres")
    public OffreVue publier(Appelant appelant, @RequestBody NouvelleOffre n) {
        appelant.exiger(Role.ENCADRANT);
        OffreEncadree offre = new OffreEncadree(n.type(), n.titre(), n.domaine(), n.session(), n.credits(),
                n.capacite(), n.creditsMinimum(), n.delaiReponseJours(), appelant.id(), appelant.nom());
        if (n.organisationExterne()) {
            offre.marquerOrganisationExterne();
        }
        return vue(catalogue.publierOffre(appelant, offre));
    }

    public record ModificationOffre(String titre, String domaine, double credits, int capacite) {
    }

    @PutMapping("/offres/{id}")
    public OffreVue modifier(Appelant appelant, @PathVariable UUID id, @RequestBody ModificationOffre m) {
        return vue(catalogue.modifierOffre(appelant, id, m.titre(), m.domaine(), m.credits(), m.capacite()));
    }

    public record Decision(boolean approuve, String motif) {
    }

    @PostMapping("/offres/{id}/validation")
    public OffreVue valider(Appelant appelant, @PathVariable UUID id, @RequestBody Decision d) {
        return vue(catalogue.validerOffre(appelant, id, d.approuve()));
    }

    @DeleteMapping("/offres/{id}")
    public ResponseEntity<Void> retirer(Appelant appelant, @PathVariable UUID id) {
        catalogue.retirerOffre(appelant, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reperes")
    public List<RepereVue> reperes(Appelant appelant, @RequestParam String cible) {
        return catalogue.reperesVisibles(cible).stream().map(RepereVue::de).toList();
    }

    public record NouveauRepere(String cible, String texte) {
    }

    @PostMapping("/reperes")
    public RepereVue soumettre(Appelant appelant, @RequestBody NouveauRepere r) {
        return RepereVue.de(catalogue.soumettreRepere(appelant, r.cible(), r.texte()));
    }

    @PostMapping("/reperes/{id}/moderation")
    public RepereVue moderer(Appelant appelant, @PathVariable UUID id, @RequestBody Decision d) {
        return RepereVue.de(catalogue.modererRepere(appelant, id, d.approuve()));
    }

    private ProfilEtudiant profilDe(Appelant appelant) {
        return appelant.role() == Role.ETUDIANT ? profils.lireProfil(appelant) : null;
    }

    private OffreVue vue(OffreEncadree offre) {
        return OffreVue.de(offre, offre.getType().exigeDemande() ? demandes.indicateur(offre.getId()) : null);
    }
}

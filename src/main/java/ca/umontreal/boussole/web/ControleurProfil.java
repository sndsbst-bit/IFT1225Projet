package ca.umontreal.boussole.web;

import java.util.Set;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.profil.ProfilService;
import ca.umontreal.boussole.web.Vues.ProfilVue;

@RestController
@RequestMapping("/api/profil")
public class ControleurProfil {

    private final ProfilService profils;

    public ControleurProfil(ProfilService profils) {
        this.profils = profils;
    }

    @GetMapping
    public ProfilVue lire(Appelant appelant) {
        return ProfilVue.de(profils.lireProfil(appelant));
    }

    /** contenu est le texte du fichier de relevé choisi par la personne. */
    public record Import(boolean consentement, String contenu) {
    }

    @PostMapping("/import")
    public ProfilVue importer(Appelant appelant, @RequestBody Import i) {
        return ProfilVue.de(profils.importerDossier(appelant, i.consentement(), i.contenu()));
    }

    public record Saisie(Set<String> sigles) {
    }

    @PostMapping("/saisie")
    public ProfilVue saisir(Appelant appelant, @RequestBody Saisie s) {
        return ProfilVue.de(profils.saisirManuellement(appelant, s.sigles() == null ? Set.of() : s.sigles()));
    }
}

package ca.umontreal.boussole.profil;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.Appelant;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.Role;
import ca.umontreal.boussole.config.ParametresBoussole;
import ca.umontreal.boussole.depots.ProfilRepository;
import ca.umontreal.boussole.planifium.PlanifiumAdapter;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;
import ca.umontreal.boussole.synchro.DossierImporte;
import ca.umontreal.boussole.synchro.SourceDossier;

@Service
@Transactional
public class ProfilService {

    private final ProfilRepository profils;
    private final SourceDossier dossiers;
    private final SourceCatalogue catalogue;
    private final ParametresBoussole parametres;
    private final Clock horloge;

    public ProfilService(ProfilRepository profils, SourceDossier dossiers, SourceCatalogue catalogue,
                         ParametresBoussole parametres, Clock horloge) {
        this.profils = profils;
        this.dossiers = dossiers;
        this.catalogue = catalogue;
        this.parametres = parametres;
        this.horloge = horloge;
    }

    /** Crée un profil vide à la première visite. */
    public ProfilEtudiant lireProfil(Appelant appelant) {
        appelant.exiger(Role.ETUDIANT);
        return profils.findById(appelant.id()).orElseGet(() -> profils.save(new ProfilEtudiant(appelant.id(),
                appelant.matricule(), parametres.programmeParDefaut(), parametres.parcoursParDefaut())));
    }

    /** Un échec laisse le profil intact : le relevé est entièrement validé avant toute modification. */
    public ProfilEtudiant importerDossier(Appelant appelant, boolean consentement, String contenu) {
        appelant.exiger(Role.ETUDIANT);
        if (!consentement) {
            throw new RequeteInvalideException(
                    "Sans votre consentement, le relevé n'est pas lu. Vous pouvez saisir vos cours à la main.");
        }
        DossierImporte dossier = dossiers.lireDossier(contenu);
        if (!dossier.matricule().equals(appelant.matricule())) {
            throw new AccesRefuseException("Ce relevé appartient à une autre personne : il n'a pas été importé.");
        }
        ProfilEtudiant profil = lireProfil(appelant);
        profil.remplacerParImport(dossier.programmeId(), dossier.coursReussis(), LocalDateTime.now(horloge));
        return profils.save(profil);
    }

    /** Repli : la saisie remplace le dossier et reste marquée « non vérifiée ». */
    public ProfilEtudiant saisirManuellement(Appelant appelant, Set<String> saisie) {
        appelant.exiger(Role.ETUDIANT);
        Set<String> sigles = saisie.stream().map(PlanifiumAdapter::normaliserSigle)
                .filter(s -> !s.isEmpty()).collect(Collectors.toCollection(TreeSet::new));
        if (sigles.isEmpty()) {
            throw new RequeteInvalideException("Indiquez au moins un cours réussi.");
        }
        List<String> malFormes = sigles.stream().filter(s -> !PlanifiumAdapter.estSigleComplet(s)).toList();
        if (!malFormes.isEmpty()) {
            throw new RequeteInvalideException("Sigles invalides : " + String.join(", ", malFormes) + ".");
        }
        ProfilEtudiant profil = lireProfil(appelant);
        profil.remplacerParSaisie(avecCredits(sigles));
        return profils.save(profil);
    }

    private List<CoursReussi> avecCredits(Set<String> sigles) {
        Map<String, Cours> connus;
        try {
            connus = catalogue.chercherCours(sigles, parametres.sessionParDefaut()).stream()
                    .collect(Collectors.toMap(Cours::sigle, Function.identity()));
        } catch (SourceIndisponibleException panne) {
            return sigles.stream().map(s -> new CoursReussi(s, Cours.CREDITS_SUPPOSES)).toList();
        }
        List<CoursReussi> cours = new ArrayList<>();
        for (String sigle : sigles) {
            Cours c = connus.get(sigle);
            cours.add(new CoursReussi(sigle, c == null ? Cours.CREDITS_SUPPOSES : c.credits()));
        }
        return cours;
    }
}

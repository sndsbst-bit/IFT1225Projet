package ca.umontreal.boussole.catalogue;

import static ca.umontreal.boussole.JeuxDEssai.CAMILLE;
import static ca.umontreal.boussole.JeuxDEssai.CONSEIL;
import static ca.umontreal.boussole.JeuxDEssai.LAVOIE;
import static ca.umontreal.boussole.JeuxDEssai.OKONKWO;
import static ca.umontreal.boussole.JeuxDEssai.activite;
import static ca.umontreal.boussole.JeuxDEssai.horlogeAu;
import static ca.umontreal.boussole.JeuxDEssai.ift2015;
import static ca.umontreal.boussole.JeuxDEssai.p1;
import static ca.umontreal.boussole.JeuxDEssai.p2;
import static ca.umontreal.boussole.JeuxDEssai.p3;
import static ca.umontreal.boussole.JeuxDEssai.p4;
import static ca.umontreal.boussole.JeuxDEssai.profil;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.IntrouvableException;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import ca.umontreal.boussole.demandes.DemandeService;
import ca.umontreal.boussole.depots.OffreRepository;
import ca.umontreal.boussole.depots.RepereRepository;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;

class CatalogueServiceTest {

    private final SourceCatalogue source = mock(SourceCatalogue.class);
    private final OffreRepository offres = mock(OffreRepository.class);
    private final RepereRepository reperes = mock(RepereRepository.class);
    private final DemandeService demandes = mock(DemandeService.class);
    private final OffreEncadree p2 = p2();
    private final OffreEncadree p4 = p4();
    private final OffreEncadree seminaire = activite(TypeOffre.SEMINAIRE, "Sécurité logicielle");

    @BeforeEach
    void preparerLesDoublures() {
        when(offres.save(any())).thenAnswer(i -> i.getArgument(0));
        when(reperes.save(any())).thenAnswer(i -> i.getArgument(0));
        when(offres.findByEtatOrderByTitre(EtatOffre.PUBLIEE)).thenReturn(List.of(p1(), p2, p3(), p4, seminaire));
    }

    private CatalogueService serviceAu(String date) {
        return new CatalogueService(source, offres, reperes, demandes, horlogeAu(date));
    }

    private static FiltreOffre filtre(Set<TypeOffre> types, String domaine, boolean admissibles) {
        return new FiltreOffre("", types, domaine, "A26", admissibles, false);
    }

    @Test
    @DisplayName("T12 (nominal) : type, domaine et admissibilité se combinent")
    void filtresCombines() {
        // Act
        ResultatRecherche resultat = serviceAu("2026-09-08")
                .rechercher(filtre(Set.of(TypeOffre.PROJET_SUPERVISE), "Systèmes", true), profil());
        // Assert
        assertThat(resultat.offres()).containsExactlyInAnyOrder(p2, p4);
    }

    @Test
    @DisplayName("T12 (nominal) : un séminaire se trouve par son type")
    void filtreParType() {
        // Act
        ResultatRecherche resultat = serviceAu("2026-09-08").rechercher(filtre(Set.of(TypeOffre.SEMINAIRE), "", false), profil());
        // Assert
        assertThat(resultat.offres()).containsExactly(seminaire);
    }

    @Test
    @DisplayName("T12 (nominal) : un domaine sans offre donne une liste vide expliquée")
    void aucunResultat() {
        // Act
        ResultatRecherche resultat = serviceAu("2026-09-08").rechercher(filtre(Set.of(), "Cuisine", false), profil());
        // Assert
        assertThat(resultat.offres()).isEmpty();
        assertThat(resultat.avertissement()).contains("Aucune offre ne correspond");
    }

    @Test
    @DisplayName("Recherche nominale : le cours trouvé porte la date de ses données")
    void rechercheDeCours() {
        // Arrange
        when(source.rechercherCours("ift 2015", "A26")).thenReturn(List.of(ift2015()));
        // Act
        ResultatRecherche resultat = serviceAu("2026-09-08").rechercher(
                new FiltreOffre("ift 2015", Set.of(), "", "A26", false, true), profil());
        // Assert
        assertThat(resultat.cours()).extracting(Cours::sigle).containsExactly("IFT2015");
        assertThat(resultat.donneesDatees()).isEqualTo(ift2015().recupereLe());
        assertThat(resultat.avertissement()).isNull();
    }

    @Test
    @DisplayName("T24 (échec) : si Planifium se tait, la recherche l'annonce au lieu d'échouer")
    void rechercheSansPlanifium() {
        // Arrange
        when(source.rechercherCours("logiciel", "A26")).thenThrow(new SourceIndisponibleException("muet", null));
        // Act
        ResultatRecherche resultat = serviceAu("2026-09-08").rechercher(
                new FiltreOffre("logiciel", Set.of(), "", "A26", false, true), profil());
        // Assert
        assertThat(resultat.cours()).isEmpty();
        assertThat(resultat.avertissement()).contains("Planifium ne répond pas");
    }

    @Test
    @DisplayName("Détail (échec) : un sigle inconnu de Planifium est introuvable")
    void sigleInconnu() {
        // Arrange
        when(source.chercherCours(List.of("ZZZ9999"), "A26")).thenReturn(List.of());
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-08").cours("zzz 9999", "A26"))
                .isInstanceOf(IntrouvableException.class).hasMessageContaining("Vérifiez le sigle");
    }

    @Test
    @DisplayName("T30 (échec) : seule la personne responsable modifie son offre")
    void modificationSansDroit() {
        // Arrange
        when(offres.findById(p2.getId())).thenReturn(Optional.of(p2));
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-08").modifierOffre(LAVOIE, p2.getId(), "Autre", "Autre", 3, 5))
                .isInstanceOf(AccesRefuseException.class);
        assertThat(p2.getTitre()).isEqualTo("Tolérance aux pannes");
    }

    @Test
    @DisplayName("T32 (échec) : une offre retirée ne redevient pas publiée")
    void transitionInterdite() {
        // Arrange
        when(offres.findById(p2.getId())).thenReturn(Optional.of(p2));
        CatalogueService service = serviceAu("2026-09-08");
        service.retirerOffre(OKONKWO, p2.getId());
        // Act et Assert
        assertThatThrownBy(() -> service.publierOffre(OKONKWO, p2)).isInstanceOf(TransitionInterditeException.class);
        verify(demandes).fermerDemandesDe(p2.getId());
    }

    @Test
    @DisplayName("T32 (nominal) : l'offre d'une organisation externe attend le conseil")
    void offreExterne() {
        // Arrange
        OffreEncadree stage = new OffreEncadree(TypeOffre.STAGE, "Stage", "Web", "A26", 3, 1, 30, 7, LAVOIE.id(), LAVOIE.nom());
        stage.marquerOrganisationExterne();
        when(offres.findById(stage.getId())).thenReturn(Optional.of(stage));
        CatalogueService service = serviceAu("2026-09-08");
        // Act
        EtatOffre apresPublication = service.publierOffre(LAVOIE, stage).getEtat();
        EtatOffre apresValidation = service.validerOffre(CONSEIL, stage.getId(), true).getEtat();
        // Assert
        assertThat(apresPublication).isEqualTo(EtatOffre.EN_VALIDATION);
        assertThat(apresValidation).isEqualTo(EtatOffre.PUBLIEE);
    }

    @Test
    @DisplayName("T25 (nominal) : un repère est invisible avant la modération, visible après")
    void moderationDUnRepere() {
        // Arrange
        CatalogueService service = serviceAu("2026-10-01");
        Repere repere = service.soumettreRepere(CAMILLE, "ift 2255", "Environ 12 h par semaine");
        when(reperes.findById(repere.getId())).thenReturn(Optional.of(repere));
        when(reperes.findByCible("IFT2255")).thenReturn(List.of(repere));
        List<Repere> avant = service.reperesVisibles("IFT2255");
        // Act
        service.modererRepere(CONSEIL, repere.getId(), true);
        // Assert
        assertThat(avant).isEmpty();
        assertThat(service.reperesVisibles("IFT2255")).containsExactly(repere);
    }

    @Test
    @DisplayName("T25 (limite) : soumis à l'automne 2026, il disparaît après l'été 2027")
    void expirationDUnRepere() {
        // Arrange
        Repere repere = serviceAu("2026-10-01").soumettreRepere(CAMILLE, "IFT2255", "Environ 12 h par semaine");
        repere.moderer(true);
        when(reperes.findByCible("IFT2255")).thenReturn(List.of(repere));
        // Act
        List<Repere> dernierJour = serviceAu("2027-08-31").reperesVisibles("IFT2255");
        List<Repere> lendemain = serviceAu("2027-09-01").reperesVisibles("IFT2255");
        // Assert
        assertThat(dernierJour).containsExactly(repere);
        assertThat(lendemain).isEmpty();
    }

    @Test
    @DisplayName("T25 (échec) : un repère refusé n'est jamais affiché")
    void repereRefuse() {
        // Arrange
        CatalogueService service = serviceAu("2026-10-01");
        Repere repere = service.soumettreRepere(CAMILLE, "IFT2255", "Texte hors sujet");
        when(reperes.findById(repere.getId())).thenReturn(Optional.of(repere));
        when(reperes.findByCible("IFT2255")).thenReturn(List.of(repere));
        // Act
        service.modererRepere(CONSEIL, repere.getId(), false);
        // Assert
        assertThat(service.reperesVisibles("IFT2255")).isEmpty();
    }
}

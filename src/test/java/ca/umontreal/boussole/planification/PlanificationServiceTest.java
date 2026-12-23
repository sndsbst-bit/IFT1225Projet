package ca.umontreal.boussole.planification;

import static ca.umontreal.boussole.JeuxDEssai.ALEX;
import static ca.umontreal.boussole.JeuxDEssai.CAMILLE;
import static ca.umontreal.boussole.JeuxDEssai.cours;
import static ca.umontreal.boussole.JeuxDEssai.horlogeAu;
import static ca.umontreal.boussole.JeuxDEssai.ift2015;
import static ca.umontreal.boussole.JeuxDEssai.ift2105;
import static ca.umontreal.boussole.JeuxDEssai.limiteAbandon;
import static ca.umontreal.boussole.JeuxDEssai.limiteModification;
import static ca.umontreal.boussole.JeuxDEssai.parametres;
import static ca.umontreal.boussole.JeuxDEssai.planAvec;
import static ca.umontreal.boussole.JeuxDEssai.profil;
import static ca.umontreal.boussole.JeuxDEssai.programme;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import ca.umontreal.boussole.JeuxDEssai;
import ca.umontreal.boussole.catalogue.CatalogueService;
import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.catalogue.TypeBloc;
import ca.umontreal.boussole.catalogue.TypeOffre;
import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import ca.umontreal.boussole.depots.EcheanceRepository;
import ca.umontreal.boussole.depots.PlanRepository;
import ca.umontreal.boussole.echeances.TypeEcheance;
import ca.umontreal.boussole.planifium.SourceCatalogue;
import ca.umontreal.boussole.planifium.SourceIndisponibleException;
import ca.umontreal.boussole.profil.ProfilService;
import ca.umontreal.boussole.regles.MoteurRegles;
import ca.umontreal.boussole.regles.RegleCapaciteCours;
import ca.umontreal.boussole.regles.RegleConflitHoraire;
import ca.umontreal.boussole.regles.RegleEcheance;
import ca.umontreal.boussole.regles.RegleEligibilite;
import ca.umontreal.boussole.regles.ReglePlafondCredits;
import ca.umontreal.boussole.regles.RegleRattachementProgramme;
import ca.umontreal.boussole.regles.RegleTempsPlein;
import ca.umontreal.boussole.regles.StatutVerdict;
import ca.umontreal.boussole.regles.Verdict;

/** Le service et les vraies règles ; dépôts, catalogue et Planifium sont des doublures. */
class PlanificationServiceTest {

    private final PlanRepository plans = mock(PlanRepository.class);
    private final ProfilService profils = mock(ProfilService.class);
    private final CatalogueService catalogue = mock(CatalogueService.class);
    private final SourceCatalogue planifium = mock(SourceCatalogue.class);
    private final EcheanceRepository echeances = mock(EcheanceRepository.class);

    @BeforeEach
    void preparerLesDoublures() {
        when(plans.save(any())).thenAnswer(i -> i.getArgument(0));
        when(profils.lireProfil(any())).thenReturn(profil());
        when(catalogue.programme("117510")).thenReturn(programme());
        when(echeances.findBySessionAndType("A26", TypeEcheance.MODIFICATION_SANS_FRAIS)).thenReturn(Optional.of(limiteModification()));
        when(echeances.findBySessionAndType("A26", TypeEcheance.ABANDON_AVEC_FRAIS)).thenReturn(Optional.of(limiteAbandon()));
        planifiumRepond();
        catalogueContient(ift2015(), ift2105(), cours("IFT2035"), cours("IFT3225"), cours("IFT2905"),
                cours("COM1500"), cours("FINA10200"), cours("IFT3395"), cours("PSY1000"));
    }

    private PlanificationService serviceAu(String date) {
        return new PlanificationService(plans, profils, catalogue, new MoteurRegles(List.of(
                new RegleEligibilite(planifium), new RegleConflitHoraire(planifium), new ReglePlafondCredits(parametres()),
                new RegleTempsPlein(parametres()), new RegleRattachementProgramme(), new RegleCapaciteCours(),
                new RegleEcheance(echeances, horlogeAu(date)))), horlogeAu(date));
    }

    private void catalogueContient(Cours... cours) {
        Map<String, Cours> parSigle = new HashMap<>();
        for (Cours c : cours) {
            parSigle.put(c.sigle(), c);
            when(catalogue.cours(eq(c.sigle()), anyString())).thenReturn(c);
        }
        when(catalogue.coursDuPlan(any(), anyString())).thenReturn(parSigle);
    }

    private void planifiumRepond(Verdict... verdicts) {
        when(planifium.verifierPlan(any(), any(), any(), any(), any())).thenReturn(List.of(verdicts));
    }

    private PlanDeSession planConserve(Cours... cours) {
        PlanDeSession plan = planAvec(cours);
        when(plans.findById(plan.getId())).thenReturn(Optional.of(plan));
        when(plans.findByEtudiantIdAndSession(CAMILLE.id(), plan.getSession())).thenReturn(Optional.of(plan));
        return plan;
    }

    @Test
    @DisplayName("Ajout nominal : le cours est conservé dans le plan avec sa section unique")
    void ajoutAccepte() {
        // Arrange
        PlanDeSession plan = planConserve();
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "IFT2015", null);
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(plan.sectionsChoisies()).containsExactly("A26IFT2015A");
        verify(plans).save(plan);
    }

    @Test
    @DisplayName("T04 (nominal) : un préalable manquant refuse l'ajout et laisse le plan intact")
    void prealableManquant() {
        // Arrange
        PlanDeSession plan = planConserve();
        planifiumRepond(Verdict.de(RegleEligibilite.CODE, StatutVerdict.BLOQUANTE,
                "Préalable manquant pour IFT3395 : IFT2015.", "IFT3395"));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "IFT3395", null);
        // Assert
        assertThat(resultat.applique()).isFalse();
        assertThat(resultat.verdicts()).filteredOn(Verdict::estBloquant).extracting(Verdict::message)
                .containsExactly("Préalable manquant pour IFT3395 : IFT2015.");
        assertThat(plan.getElements()).isEmpty();
        verify(plans, never()).save(any());
    }

    @Test
    @DisplayName("T05 (limite) : un préalable inconnu permet l'ajout avec la mention « à vérifier »")
    void prealableInconnu() {
        // Arrange
        PlanDeSession plan = planConserve();
        planifiumRepond(new Verdict(RegleEligibilite.CODE, StatutVerdict.A_VERIFIER, "À vérifier.",
                List.of("autorisation du département"), List.of("IFT2035")));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "IFT2035", null);
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(plan.getElements().getFirst().getMention()).isEqualTo("à vérifier");
        assertThat(resultat.verdicts()).filteredOn(v -> v.codeRegle().equals(RegleEligibilite.CODE))
                .extracting(Verdict::statut).containsExactly(StatutVerdict.A_VERIFIER);
    }

    @Test
    @DisplayName("T06 (échec) : la section en conflit est refusée")
    void sectionEnConflit() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015());
        planifiumRepond(Verdict.de(RegleConflitHoraire.CODE, StatutVerdict.BLOQUANTE, "Conflit.", "IFT2015", "IFT2105"));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "IFT2105", "A26IFT2105A");
        // Assert
        assertThat(resultat.applique()).isFalse();
        assertThat(plan.siglesPrevus()).containsExactly("IFT2015");
    }

    @Test
    @DisplayName("T06 (suite) : la section B sans conflit est acceptée")
    void autreSectionAcceptee() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015());
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "IFT2105", "A26IFT2105B");
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(plan.sectionsChoisies()).contains("A26IFT2105B");
    }

    @Test
    @DisplayName("T01 (nominal) : un cours prévu augmente le maximum possible, pas le minimum sûr")
    void progressionParBloc() {
        // Arrange
        planConserve(ift2015());
        // Act
        List<ProgressionBloc> progression = serviceAu("2026-09-08").calculerProgression(CAMILLE, "A26");
        // Assert
        assertThat(progression).containsExactly(
                new ProgressionBloc(TypeBloc.OBLIGATOIRE, 51, 21, 24),
                new ProgressionBloc(TypeBloc.OPTION, 30, 6, 6),
                new ProgressionBloc(TypeBloc.CHOIX, 9, 3, 3));
    }

    @Test
    @DisplayName("T07 (nominal) : un cours hors programme ne change pas la progression")
    void horsProgrammeSansEffet() {
        // Arrange
        planConserve(cours("FINA10200"));
        // Act
        List<ProgressionBloc> progression = serviceAu("2026-09-08").calculerProgression(CAMILLE, "A26");
        // Assert
        assertThat(progression).allMatch(b -> b.minimumSur() == b.maximumPossible());
    }

    @Test
    @DisplayName("T08 (nominal) : les activités valent 0 crédit")
    void activitesSansCredit() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015());
        OffreEncadree seminaire = JeuxDEssai.activite(TypeOffre.SEMINAIRE, "Sécurité logicielle");
        when(catalogue.offre(seminaire.getId())).thenReturn(seminaire);
        // Act
        serviceAu("2026-09-08").ajouterActivite(CAMILLE, plan.getId(), seminaire.getId());
        // Assert
        assertThat(plan.getElements()).hasSize(2);
        assertThat(plan.totalCredits()).isEqualTo(3);
    }

    @Test
    @DisplayName("T11 (limite) : à 6 crédits, la confirmation est refusée sans accord")
    void confirmationSansAccord() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015(), cours("IFT2035"));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").confirmerPlan(CAMILLE, plan.getId(), false);
        // Assert
        assertThat(resultat.applique()).isFalse();
        assertThat(plan.getStatut()).isEqualTo(StatutPlan.BROUILLON);
    }

    @Test
    @DisplayName("T11 (limite) : à 6 crédits, la confirmation réussit si la conséquence est acceptée")
    void confirmationAvecAccord() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015(), cours("IFT2035"));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").confirmerPlan(CAMILLE, plan.getId(), true);
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(plan.getStatut()).isEqualTo(StatutPlan.CONFIRME);
        assertThat(plan.isConsequenceTempsPartielAcceptee()).isTrue();
    }

    @Test
    @DisplayName("T11 (limite) : à 12 crédits, la confirmation ne demande rien")
    void confirmationTempsPlein() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015(), cours("IFT2035"), ift2105(), cours("COM1500"));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").confirmerPlan(CAMILLE, plan.getId(), false);
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(resultat.verdicts()).noneMatch(v -> v.statut() == StatutVerdict.AVERTISSEMENT);
    }

    @Test
    @DisplayName("T13 (limite) : l'ajout qui dépasse 18 crédits est refusé")
    void ajoutAuDelaDuPlafond() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015(), cours("IFT2035"), ift2105(), cours("IFT3225"), cours("IFT2905"), cours("COM1500"));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "FINA10200", null);
        // Assert
        assertThat(resultat.applique()).isFalse();
        assertThat(plan.totalCredits()).isEqualTo(18);
    }

    @Test
    @DisplayName("T23 (limite) : une intention est estimée, sans crédit, et compte les cours prévus avant")
    void intentionSessionSuivante() {
        // Arrange
        PlanDeSession automne = planConserve(ift2015());
        PlanDeSession hiver = new PlanDeSession(CAMILLE.id(), "H27");
        when(plans.findByEtudiantIdAndSession(CAMILLE.id(), "H27")).thenReturn(Optional.of(hiver));
        when(plans.findByEtudiantId(CAMILLE.id())).thenReturn(List.of(automne, hiver));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").projeterIntention(CAMILLE, "H27", "IFT3395");
        // Assert
        ElementPlan intention = hiver.getElements().getFirst();
        assertThat(resultat.applique()).isTrue();
        assertThat(intention.getEtat()).isEqualTo(EtatElement.INTENTION);
        assertThat(intention.getMention()).isEqualTo("offre estimée");
        assertThat(hiver.totalCredits()).isZero();
        verify(planifium).verifierPlan(eq("H27"), eq(List.of("IFT3395")), any(),
                ArgumentMatchers.<Set<String>>argThat(r -> r.contains("IFT2015")), eq("117510"));
    }

    @Test
    @DisplayName("T23 (limite) : un préalable prévu à la même session ne compte pas")
    void intentionMemeSession() {
        // Arrange
        PlanDeSession hiver = new PlanDeSession(CAMILLE.id(), "H27");
        hiver.ajouter(ElementPlan.pourIntention(ift2015(), null));
        when(plans.findByEtudiantIdAndSession(CAMILLE.id(), "H27")).thenReturn(Optional.of(hiver));
        when(plans.findByEtudiantId(CAMILLE.id())).thenReturn(List.of(hiver));
        planifiumRepond(Verdict.de(RegleEligibilite.CODE, StatutVerdict.BLOQUANTE,
                "IFT3395 exige IFT2015, planifié à la même session.", "IFT3395", "IFT2015"));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").projeterIntention(CAMILLE, "H27", "IFT3395");
        // Assert
        assertThat(resultat.applique()).isFalse();
        verify(planifium).verifierPlan(any(), any(), any(),
                ArgumentMatchers.<Set<String>>argThat(r -> !r.contains("IFT2015")), any());
    }

    @Test
    @DisplayName("T24 (échec) : Planifium muet et cache vide, l'ajout est noté « non vérifiable »")
    void ajoutSansPlanifium() {
        // Arrange
        PlanDeSession plan = planConserve();
        when(catalogue.cours("IFT2105", "A26")).thenThrow(new SourceIndisponibleException("Planifium ne répond pas.", null));
        planifiumRepond(Verdict.de(RegleEligibilite.CODE, StatutVerdict.NON_VERIFIABLE, "Préalables non vérifiables."));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "IFT2105", null);
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(plan.getElements().getFirst().getMention()).isEqualTo("non vérifiable");
    }

    @Test
    @DisplayName("T24 (échec) : Planifium muet, le plafond de crédits bloque quand même")
    void plafondSansPlanifium() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015(), cours("IFT2035"), ift2105(), cours("IFT3225"), cours("IFT2905"), cours("COM1500"));
        when(catalogue.cours("PSY1000", "A26")).thenThrow(new SourceIndisponibleException("Planifium ne répond pas.", null));
        planifiumRepond(Verdict.de(RegleEligibilite.CODE, StatutVerdict.NON_VERIFIABLE, "Préalables non vérifiables."));
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "PSY1000", null);
        // Assert
        assertThat(resultat.verdicts()).filteredOn(Verdict::estBloquant).extracting(Verdict::codeRegle)
                .containsExactly(ReglePlafondCredits.CODE);
    }

    @Test
    @DisplayName("T26 (nominal) : retirer un cours recalcule le total et annule la confirmation")
    void retraitSansFrais() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015(), cours("IFT2035"));
        plan.confirmer(true);
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-10").retirerElement(CAMILLE, plan.getId(),
                plan.getElements().getFirst().getId(), false);
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(plan.totalCredits()).isEqualTo(3);
        assertThat(plan.getStatut()).isEqualTo(StatutPlan.BROUILLON);
    }

    @Test
    @DisplayName("T27 (limite) : après la date sans frais, le retrait attend l'accord de la personne")
    void retraitAvecFraisSansAccord() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015());
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-17").retirerElement(CAMILLE, plan.getId(),
                plan.getElements().getFirst().getId(), false);
        // Assert
        assertThat(resultat.applique()).isFalse();
        assertThat(plan.siglesPrevus()).containsExactly("IFT2015");
    }

    @Test
    @DisplayName("T27 (limite) : avec l'accord, le retrait avec frais est fait")
    void retraitAvecFraisAccepte() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015());
        // Act
        ResultatPlanification resultat = serviceAu("2026-09-17").retirerElement(CAMILLE, plan.getId(),
                plan.getElements().getFirst().getId(), true);
        // Assert
        assertThat(resultat.applique()).isTrue();
        assertThat(plan.getElements()).isEmpty();
    }

    @Test
    @DisplayName("T28 (échec) : le plan d'une autre personne ne peut pas être modifié")
    void planDUneAutrePersonne() {
        // Arrange
        PlanDeSession plan = planConserve();
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-08").ajouterCours(ALEX, plan.getId(), "IFT2015", null))
                .isInstanceOf(AccesRefuseException.class);
        assertThat(plan.getElements()).isEmpty();
    }

    @Test
    @DisplayName("Ajout (échec) : un cours déjà prévu ne s'ajoute pas deux fois")
    void doublon() {
        // Arrange
        PlanDeSession plan = planConserve(ift2015());
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-08").ajouterCours(CAMILLE, plan.getId(), "IFT2015", null))
                .isInstanceOf(TransitionInterditeException.class);
    }
}

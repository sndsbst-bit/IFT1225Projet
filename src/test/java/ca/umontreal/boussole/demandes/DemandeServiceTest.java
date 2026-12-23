package ca.umontreal.boussole.demandes;

import static ca.umontreal.boussole.JeuxDEssai.CAMILLE;
import static ca.umontreal.boussole.JeuxDEssai.CONSEIL;
import static ca.umontreal.boussole.JeuxDEssai.LAVOIE;
import static ca.umontreal.boussole.JeuxDEssai.OKONKWO;
import static ca.umontreal.boussole.JeuxDEssai.cours;
import static ca.umontreal.boussole.JeuxDEssai.horlogeAu;
import static ca.umontreal.boussole.JeuxDEssai.p1;
import static ca.umontreal.boussole.JeuxDEssai.p2;
import static ca.umontreal.boussole.JeuxDEssai.p3;
import static ca.umontreal.boussole.JeuxDEssai.p4;
import static ca.umontreal.boussole.JeuxDEssai.parametres;
import static ca.umontreal.boussole.JeuxDEssai.planAvec;
import static ca.umontreal.boussole.JeuxDEssai.profil;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ca.umontreal.boussole.catalogue.EtatOffre;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import ca.umontreal.boussole.commun.AccesRefuseException;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import ca.umontreal.boussole.depots.DemandeRepository;
import ca.umontreal.boussole.depots.EntenteRepository;
import ca.umontreal.boussole.depots.OffreRepository;
import ca.umontreal.boussole.depots.PlanRepository;
import ca.umontreal.boussole.notification.Notificateur;
import ca.umontreal.boussole.planification.PlanDeSession;
import ca.umontreal.boussole.profil.ProfilService;
import ca.umontreal.boussole.regles.MoteurRegles;
import ca.umontreal.boussole.regles.RegleAdmissibiliteOffre;
import ca.umontreal.boussole.regles.RegleCapaciteOffre;
import ca.umontreal.boussole.regles.ReglePlafondCredits;
import ca.umontreal.boussole.regles.Verdict;

class DemandeServiceTest {

    private final DemandeRepository demandes = mock(DemandeRepository.class);
    private final EntenteRepository ententes = mock(EntenteRepository.class);
    private final OffreRepository offres = mock(OffreRepository.class);
    private final PlanRepository plans = mock(PlanRepository.class);
    private final ProfilService profils = mock(ProfilService.class);
    private final Notificateur notificateur = mock(Notificateur.class);

    @BeforeEach
    void preparerLesDoublures() {
        when(demandes.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ententes.save(any())).thenAnswer(i -> i.getArgument(0));
        when(offres.save(any())).thenAnswer(i -> i.getArgument(0));
        when(profils.lireProfil(CAMILLE)).thenReturn(profil());
    }

    private DemandeService serviceAu(String date) {
        MoteurRegles moteur = new MoteurRegles(List.of(new RegleCapaciteOffre(), new RegleAdmissibiliteOffre(),
                new ReglePlafondCredits(parametres())));
        return new DemandeService(demandes, ententes, offres, plans, profils, moteur, notificateur, parametres(),
                horlogeAu(date));
    }

    private OffreEncadree conservee(OffreEncadree offre) {
        when(offres.findById(offre.getId())).thenReturn(Optional.of(offre));
        return offre;
    }

    private Demande enAttente(OffreEncadree offre) {
        Demande demande = new Demande(CAMILLE.id(), CAMILLE.nom(), offre.getId(), "Bonjour", LocalDate.parse("2026-09-08"), 7);
        when(demandes.findById(demande.getId())).thenReturn(Optional.of(demande));
        when(demandes.findByEtatIn(EtatDemande.EN_ATTENTE)).thenReturn(List.of(demande));
        return demande;
    }

    private Entente ententeSoumise(Demande demande) {
        Entente entente = new Entente(demande.getId(), "Sujet", 3);
        entente.soumettre();
        when(ententes.findById(entente.getId())).thenReturn(Optional.of(entente));
        return entente;
    }

    @Test
    @DisplayName("T16 (nominal) : une demande envoyée le 8 a une échéance le 15")
    void envoi() {
        // Arrange
        OffreEncadree p2 = conservee(p2());
        // Act
        ResultatDemande resultat = serviceAu("2026-09-08").envoyer(CAMILLE, p2.getId(), "Bonjour");
        // Assert
        assertThat(resultat.demande().getEtat()).isEqualTo(EtatDemande.ENVOYEE);
        assertThat(resultat.demande().getEcheanceReponse()).isEqualTo(LocalDate.parse("2026-09-15"));
        verify(demandes).save(resultat.demande());
    }

    @Test
    @DisplayName("T10 (échec) : une offre pleine refuse la demande et propose les offres ouvertes")
    void offrePleine() {
        // Arrange
        OffreEncadree p1 = conservee(p1());
        p1.prendrePlace("x");
        p1.prendrePlace("y");
        OffreEncadree p4 = p4();
        when(offres.findByEtatOrderByTitre(EtatOffre.PUBLIEE)).thenReturn(List.of(p1, p3(), p4));
        // Act
        ResultatDemande resultat = serviceAu("2026-09-08").envoyer(CAMILLE, p1.getId(), "Bonjour");
        // Assert
        assertThat(resultat.demande()).isNull();
        assertThat(resultat.verdicts()).filteredOn(Verdict::estBloquant).extracting(Verdict::codeRegle)
                .containsExactly(RegleCapaciteOffre.CODE);
        assertThat(resultat.equivalentes()).containsExactly(p4);
        verify(demandes, never()).save(any());
    }

    @Test
    @DisplayName("T10 (suite) : avec une dérogation, la demande passe et l'historique le dit")
    void derogation() {
        // Arrange
        OffreEncadree p1 = conservee(p1());
        p1.prendrePlace("x");
        p1.prendrePlace("y");
        DemandeService service = serviceAu("2026-09-08");
        service.accorderDerogation(LAVOIE, p1.getId(), CAMILLE.id());
        // Act
        ResultatDemande resultat = service.envoyer(CAMILLE, p1.getId(), "Bonjour");
        // Assert
        assertThat(resultat.demande().getHistorique()).extracting(EvenementDemande::note)
                .contains("Envoyée grâce à une dérogation");
    }

    @Test
    @DisplayName("T22 (échec) : 60 crédits requis, aucune demande n'est créée")
    void nonAdmissible() {
        // Arrange
        OffreEncadree p3 = conservee(p3());
        // Act
        ResultatDemande resultat = serviceAu("2026-09-08").envoyer(CAMILLE, p3.getId(), "Bonjour");
        // Assert
        assertThat(resultat.demande()).isNull();
        verify(demandes, never()).save(any());
    }

    @Test
    @DisplayName("T16 (nominal) : à J-2 un rappel part, une seule fois, sans changer l'état")
    void rappelUnique() {
        // Arrange
        Demande demande = enAttente(conservee(p2()));
        DemandeService service = serviceAu("2026-09-13");
        // Act
        service.traiterDelais(LocalDate.parse("2026-09-13"));
        service.traiterDelais(LocalDate.parse("2026-09-13"));
        // Assert
        assertThat(demande.getEtat()).isEqualTo(EtatDemande.ENVOYEE);
        verify(notificateur, times(1)).envoyer(eq(OKONKWO.id()), contains("Rappel"), any());
    }

    @Test
    @DisplayName("T17 (échec) : le lendemain de l'échéance, la demande expire et la personne est prévenue")
    void expiration() {
        // Arrange
        Demande demande = enAttente(conservee(p2()));
        // Act
        serviceAu("2026-09-16").traiterDelais(LocalDate.parse("2026-09-16"));
        // Assert
        assertThat(demande.getEtat()).isEqualTo(EtatDemande.EXPIREE);
        verify(notificateur).envoyer(eq(CAMILLE.id()), contains("expirée"), contains("règle de Boussole"));
    }

    @Test
    @DisplayName("T19 (nominal) : la redirection ferme la demande et en ouvre une nouvelle")
    void redirection() {
        // Arrange
        Demande ancienne = enAttente(conservee(p2()));
        OffreEncadree p4 = conservee(p4());
        // Act
        ResultatDemande resultat = serviceAu("2026-09-12").rediriger(CAMILLE, ancienne.getId(), p4.getId());
        // Assert
        assertThat(ancienne.getEtat()).isEqualTo(EtatDemande.RETIREE);
        assertThat(resultat.demande().getOffreId()).isEqualTo(p4.getId());
        assertThat(resultat.demande().getEcheanceReponse()).isEqualTo(LocalDate.parse("2026-09-19"));
    }

    @Test
    @DisplayName("T19 (échec) : une demande expirée ne se redirige pas")
    void redirectionTropTard() {
        // Arrange
        Demande ancienne = enAttente(conservee(p2()));
        ancienne.expirer(LocalDate.parse("2026-09-16"));
        OffreEncadree p4 = conservee(p4());
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-16").rediriger(CAMILLE, ancienne.getId(), p4.getId()))
                .isInstanceOf(TransitionInterditeException.class);
        verify(demandes, never()).save(any());
    }

    @Test
    @DisplayName("T20 (nominal) : places, demandes en attente et médiane des délais")
    void indicateur() {
        // Arrange
        OffreEncadree p2 = conservee(p2());
        p2.prendrePlace("x");
        List<Demande> traitees = IntStream.of(2, 3, 3, 6, 9).mapToObj(delai -> {
            Demande d = new Demande("x", "X", p2.getId(), "", LocalDate.parse("2026-09-01"), 14);
            d.repondre(true, null, LocalDate.parse("2026-09-01").plusDays(delai));
            return d;
        }).toList();
        when(demandes.findTop10ByOffreIdAndEtatInOrderByRepondueLeDesc(p2.getId(), EtatDemande.TRAITEES)).thenReturn(traitees);
        when(demandes.countByOffreIdAndEtatIn(p2.getId(), EtatDemande.EN_ATTENTE)).thenReturn(9L);
        // Act
        IndicateurDisponibilite indicateur = serviceAu("2026-09-20").indicateur(p2.getId());
        // Assert
        assertThat(indicateur.placesRestantes()).isEqualTo(2);
        assertThat(indicateur.demandesEnAttente()).isEqualTo(9);
        assertThat(indicateur.delaiHabituelJours()).isEqualTo(3);
    }

    @Test
    @DisplayName("T20 (nominal) : sous 3 réponses, pas de délai habituel ; aucun champ ne nomme une personne")
    void indicateurSansHistorique() {
        // Arrange
        OffreEncadree p4 = conservee(p4());
        // Act
        IndicateurDisponibilite indicateur = serviceAu("2026-09-20").indicateur(p4.getId());
        // Assert
        assertThat(indicateur.delaiHabituelJours()).isNull();
        assertThat(Arrays.stream(IndicateurDisponibilite.class.getRecordComponents()).map(RecordComponent::getName))
                .containsExactlyInAnyOrder("placesRestantes", "demandesEnAttente", "delaiHabituelJours",
                        "demandesTraiteesBase", "calculeLe");
    }

    @Test
    @DisplayName("T21 (nominal) : réponse, entente, conseil, puis le projet entre dans le plan")
    void processusComplet() {
        // Arrange
        OffreEncadree p1 = conservee(p1());
        Demande demande = enAttente(p1);
        PlanDeSession plan = new PlanDeSession(CAMILLE.id(), "A26");
        when(plans.findByEtudiantIdAndSession(CAMILLE.id(), "A26")).thenReturn(Optional.of(plan));
        DemandeService service = serviceAu("2026-09-11");
        // Act
        service.repondre(LAVOIE, demande.getId(), true, null);
        Entente entente = service.proposerEntente(LAVOIE, demande.getId(), "Correcteur automatique");
        when(ententes.findById(entente.getId())).thenReturn(Optional.of(entente));
        service.soumettreEntente(CAMILLE, entente.getId());
        service.deciderEntente(CONSEIL, entente.getId(), true, null);
        // Assert
        assertThat(demande.getEtat()).isEqualTo(EtatDemande.ACCEPTEE);
        assertThat(entente.getEtat()).isEqualTo(EtatEntente.APPROUVEE);
        assertThat(p1.placesRestantes()).isEqualTo(1);
        assertThat(plan.totalCredits()).isEqualTo(3);
    }

    @Test
    @DisplayName("T21 (échec) : pas d'entente sans demande acceptée")
    void ententeSansAcceptation() {
        // Arrange
        Demande demande = enAttente(conservee(p1()));
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-11").proposerEntente(LAVOIE, demande.getId(), "Sujet"))
                .isInstanceOf(TransitionInterditeException.class);
    }

    @Test
    @DisplayName("T22 (échec) : le conseil ne refuse pas sans motif, puis refuse avec motif")
    void refusDuConseil() {
        // Arrange
        Entente entente = ententeSoumise(enAttente(conservee(p1())));
        DemandeService service = serviceAu("2026-09-14");
        // Act et Assert
        assertThatThrownBy(() -> service.deciderEntente(CONSEIL, entente.getId(), false, ""))
                .isInstanceOf(RequeteInvalideException.class);
        service.deciderEntente(CONSEIL, entente.getId(), false, "Sujet trop vaste");
        assertThat(entente.getEtat()).isEqualTo(EtatEntente.REFUSEE);
        assertThat(entente.getMotifRefus()).isEqualTo("Sujet trop vaste");
    }

    @Test
    @DisplayName("T30 (échec) : seule la personne qui encadre l'offre répond")
    void reponseSansDroit() {
        // Arrange
        Demande demande = enAttente(conservee(p1()));
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-10").repondre(OKONKWO, demande.getId(), true, null))
                .isInstanceOf(AccesRefuseException.class);
        assertThat(demande.getEtat()).isEqualTo(EtatDemande.ENVOYEE);
    }

    @Test
    @DisplayName("T31 (limite) : l'approbation est impossible si le projet dépasse le plafond")
    void approbationAuDelaDuPlafond() {
        // Arrange
        Entente entente = ententeSoumise(enAttente(conservee(p1())));
        PlanDeSession plein = planAvec(cours("IFT2015"), cours("IFT2035"), cours("IFT2105"), cours("IFT3225"),
                cours("IFT2905"), cours("COM1500"));
        when(plans.findByEtudiantIdAndSession(CAMILLE.id(), "A26")).thenReturn(Optional.of(plein));
        // Act et Assert
        assertThatThrownBy(() -> serviceAu("2026-09-14").deciderEntente(CONSEIL, entente.getId(), true, null))
                .isInstanceOf(TransitionInterditeException.class).hasMessageContaining("plafond de 18");
        assertThat(plein.totalCredits()).isEqualTo(18);
    }
}

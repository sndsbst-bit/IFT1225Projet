package ca.umontreal.boussole.demandes;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.TexteLibre;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Version;

/** Demande adressée à la personne responsable d'une offre encadrée. Seules ses méthodes changent son état. */
@Entity
public class Demande {

    /** Jours avant l'échéance où le rappel part. */
    public static final int RAPPEL_AVANT_JOURS = 2;

    @Id
    private UUID id = UUID.randomUUID();
    @Version
    private Long version;
    private String etudiantId;
    private String etudiantNom;
    private UUID offreId;
    @Enumerated(EnumType.STRING)
    private EtatDemande etat;
    private String message;
    private LocalDate envoyeeLe;
    private LocalDate echeanceReponse;
    private LocalDate repondueLe;
    private boolean relanceUtilisee;
    private boolean rappelEnvoye;
    private String motifRefus;
    @ElementCollection(fetch = FetchType.EAGER)
    @OrderColumn(name = "rang")
    private List<EvenementDemande> historique = new ArrayList<>();

    protected Demande() {
    }

    public Demande(String etudiantId, String etudiantNom, UUID offreId, String message, LocalDate envoyeeLe,
                   int delaiReponseJours) {
        this.etudiantId = etudiantId;
        this.etudiantNom = etudiantNom;
        this.offreId = offreId;
        this.message = TexteLibre.verifier(message);
        this.envoyeeLe = envoyeeLe;
        this.echeanceReponse = envoyeeLe.plusDays(delaiReponseJours);
        passerA(EtatDemande.ENVOYEE, envoyeeLe, "Demande envoyée");
    }

    public void relancer(LocalDate aujourdhui, int prolongationJours) {
        if (relanceUtilisee) {
            throw new TransitionInterditeException("Relance déjà utilisée : une seule relance est permise par demande.");
        }
        exigerEnAttente(aujourdhui);
        relanceUtilisee = true;
        rappelEnvoye = false;
        echeanceReponse = echeanceReponse.plusDays(prolongationJours);
        passerA(EtatDemande.RELANCEE, aujourdhui, "Relance : nouvelle échéance le " + echeanceReponse);
    }

    public void repondre(boolean accepte, String motif, LocalDate aujourdhui) {
        exigerEnAttente(aujourdhui);
        if (!accepte && (motif == null || motif.isBlank())) {
            throw new RequeteInvalideException("Un refus exige un motif.");
        }
        motifRefus = accepte ? null : TexteLibre.verifier(motif);
        repondueLe = aujourdhui;
        passerA(accepte ? EtatDemande.ACCEPTEE : EtatDemande.REFUSEE, aujourdhui, accepte ? "Demande acceptée" : motif);
    }

    public void retirer(LocalDate aujourdhui, String raison) {
        exigerEnAttente(aujourdhui);
        passerA(EtatDemande.RETIREE, aujourdhui, raison);
    }

    /** L'échéance est incluse : la demande expire le lendemain. Retourne vrai si l'état vient de changer. */
    public boolean expirer(LocalDate aujourdhui) {
        if (!etat.estEnAttente() || !aujourdhui.isAfter(echeanceReponse)) {
            return false;
        }
        passerA(EtatDemande.EXPIREE, aujourdhui, "Délai de réponse dépassé (règle de Boussole)");
        return true;
    }

    /** Vrai une seule fois par échéance, à partir de J-2. */
    public boolean doitEtreRappelee(LocalDate aujourdhui) {
        return etat.estEnAttente() && !rappelEnvoye
                && !aujourdhui.isBefore(echeanceReponse.minusDays(RAPPEL_AVANT_JOURS));
    }

    public void marquerRappelee() {
        rappelEnvoye = true;
    }

    public void noter(LocalDate aujourdhui, String note) {
        historique.add(new EvenementDemande(aujourdhui, etat, note));
    }

    public long joursRestants(LocalDate aujourdhui) {
        return ChronoUnit.DAYS.between(aujourdhui, echeanceReponse);
    }

    public long delaiDeReponse() {
        return ChronoUnit.DAYS.between(envoyeeLe, repondueLe);
    }

    private void exigerEnAttente(LocalDate aujourdhui) {
        if (!etat.estEnAttente() || aujourdhui.isAfter(echeanceReponse)) {
            throw new TransitionInterditeException("Cette demande n'est plus en attente d'une réponse (état " + etat + ").");
        }
    }

    private void passerA(EtatDemande suivant, LocalDate quand, String note) {
        etat = suivant;
        historique.add(new EvenementDemande(quand, suivant, note));
    }

    public UUID getId() { return id; }
    public String getEtudiantId() { return etudiantId; }
    public String getEtudiantNom() { return etudiantNom; }
    public UUID getOffreId() { return offreId; }
    public EtatDemande getEtat() { return etat; }
    public String getMessage() { return message; }
    public LocalDate getEnvoyeeLe() { return envoyeeLe; }
    public LocalDate getEcheanceReponse() { return echeanceReponse; }
    public LocalDate getRepondueLe() { return repondueLe; }
    public boolean isRelanceUtilisee() { return relanceUtilisee; }
    public boolean isRappelEnvoye() { return rappelEnvoye; }
    public String getMotifRefus() { return motifRefus; }
    public List<EvenementDemande> getHistorique() { return List.copyOf(historique); }
}

package ca.umontreal.boussole.demandes;

import java.util.UUID;

import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.TexteLibre;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

/** Entente de projet issue d'une demande acceptée, décidée par le conseil de programme (EX-12). */
@Entity
public class Entente {

    @Id
    private UUID id = UUID.randomUUID();
    @Version
    private Long version;
    private UUID demandeId;
    private String sujet;
    private double credits;
    @Enumerated(EnumType.STRING)
    private EtatEntente etat = EtatEntente.PROPOSEE;
    private String motifRefus;

    protected Entente() {
    }

    public Entente(UUID demandeId, String sujet, double credits) {
        this.demandeId = demandeId;
        this.sujet = TexteLibre.verifier(sujet);
        this.credits = credits;
    }

    public void soumettre() {
        exiger(EtatEntente.PROPOSEE);
        etat = EtatEntente.SOUMISE_CONSEIL;
    }

    public void approuver(boolean approuve, String motif) {
        exiger(EtatEntente.SOUMISE_CONSEIL);
        if (!approuve && (motif == null || motif.isBlank())) {
            throw new RequeteInvalideException("Un refus du conseil exige un motif.");
        }
        motifRefus = approuve ? null : TexteLibre.verifier(motif);
        etat = approuve ? EtatEntente.APPROUVEE : EtatEntente.REFUSEE;
    }

    private void exiger(EtatEntente attendu) {
        if (etat != attendu) {
            throw new TransitionInterditeException("L'entente est " + etat + " ; cette étape exige " + attendu + ".");
        }
    }

    public UUID getId() { return id; }
    public UUID getDemandeId() { return demandeId; }
    public String getSujet() { return sujet; }
    public double getCredits() { return credits; }
    public EtatEntente getEtat() { return etat; }
    public String getMotifRefus() { return motifRefus; }
}

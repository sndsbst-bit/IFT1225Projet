package ca.umontreal.boussole.catalogue;

import java.time.LocalDate;
import java.util.UUID;

import ca.umontreal.boussole.commun.CodeSession;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

/** Repère partagé sur un cours ou une offre (EX-15). L'auteur est conservé mais jamais affiché. */
@Entity
public class Repere {

    @Id
    private UUID id = UUID.randomUUID();
    @Version
    private Long version;
    private String cible;
    private String texte;
    @Enumerated(EnumType.STRING)
    private StatutRepere statut = StatutRepere.EN_MODERATION;
    private String auteurId;
    private LocalDate soumisLe;
    private LocalDate expireLe;

    protected Repere() {
    }

    public Repere(String cible, String texte, String auteurId, LocalDate soumisLe) {
        this.cible = cible;
        this.texte = texte;
        this.auteurId = auteurId;
        this.soumisLe = soumisLe;
        this.expireLe = CodeSession.contenant(soumisLe).suivante().suivante().fin();
    }

    public boolean estVisible(LocalDate aujourdhui) {
        return statut == StatutRepere.PUBLIE && !aujourdhui.isAfter(expireLe);
    }

    public void moderer(boolean accepte) {
        if (statut != StatutRepere.EN_MODERATION) {
            throw new TransitionInterditeException("Ce repère a déjà été modéré.");
        }
        statut = accepte ? StatutRepere.PUBLIE : StatutRepere.REFUSE;
    }

    public UUID getId() { return id; }
    public String getCible() { return cible; }
    public String getTexte() { return texte; }
    public StatutRepere getStatut() { return statut; }
    public LocalDate getExpireLe() { return expireLe; }
}

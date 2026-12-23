package ca.umontreal.boussole.planification;

import java.time.LocalDateTime;
import java.util.UUID;

import ca.umontreal.boussole.catalogue.Cours;
import ca.umontreal.boussole.catalogue.OffreEncadree;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

/** Un cours OU une offre dans un plan. Le sigle, le titre et les crédits sont copiés au moment de l'ajout. */
@Entity
public class ElementPlan {

    @Id
    private UUID id = UUID.randomUUID();
    @Version
    private Long version;
    @Enumerated(EnumType.STRING)
    private EtatElement etat;
    private String sigle;
    private String sectionId;
    private UUID offreId;
    private String titre;
    private double credits;
    private LocalDateTime ajouteLe;
    /** Réserve à garder visible : « à vérifier », « non vérifiable », « offre estimée ». */
    private String mention;

    protected ElementPlan() {
    }

    private ElementPlan(EtatElement etat, String titre, double credits, LocalDateTime ajouteLe) {
        this.etat = etat;
        this.titre = titre;
        this.credits = credits;
        this.ajouteLe = ajouteLe;
    }

    public static ElementPlan pourCours(Cours cours, String sectionId, LocalDateTime quand) {
        ElementPlan e = new ElementPlan(EtatElement.PREVU, cours.titre(), cours.credits(), quand);
        e.sigle = cours.sigle();
        e.sectionId = sectionId;
        return e;
    }

    public static ElementPlan pourIntention(Cours cours, LocalDateTime quand) {
        ElementPlan e = pourCours(cours, null, quand);
        e.etat = EtatElement.INTENTION;
        return e;
    }

    public static ElementPlan pourOffre(OffreEncadree offre, LocalDateTime quand) {
        ElementPlan e = new ElementPlan(EtatElement.CONFIRME, offre.getTitre(),
                offre.getType().exigeDemande() ? offre.getCredits() : 0, quand);
        e.offreId = offre.getId();
        return e;
    }

    public boolean estCours() {
        return sigle != null;
    }

    /** Une intention n'est pas une place obtenue : elle ne compte pas dans les crédits de la session. */
    public boolean estCredite() {
        return credits > 0 && etat != EtatElement.INTENTION;
    }

    public void noter(String nouvelleMention) {
        mention = nouvelleMention;
    }

    public UUID getId() { return id; }
    public EtatElement getEtat() { return etat; }
    public String getSigle() { return sigle; }
    public String getSectionId() { return sectionId; }
    public UUID getOffreId() { return offreId; }
    public String getTitre() { return titre; }
    public double getCredits() { return credits; }
    public LocalDateTime getAjouteLe() { return ajouteLe; }
    public String getMention() { return mention; }
}

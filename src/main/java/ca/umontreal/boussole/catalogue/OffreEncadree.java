package ca.umontreal.boussole.catalogue;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import ca.umontreal.boussole.commun.CodeSession;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.commun.TexteLibre;
import ca.umontreal.boussole.commun.TransitionInterditeException;
import ca.umontreal.boussole.profil.ProfilEtudiant;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

@Entity
public class OffreEncadree {

    @Id
    private UUID id = UUID.randomUUID();
    @Version
    private Long version;
    @Enumerated(EnumType.STRING)
    private TypeOffre type;
    private String titre;
    private String domaine;
    private String session;
    private double credits;
    private int capacite;
    private int placesPrises;
    private int creditsMinimum;
    private int delaiReponseJours;
    @Enumerated(EnumType.STRING)
    private EtatOffre etat = EtatOffre.BROUILLON;
    private String responsableId;
    private String responsableNom;
    private boolean organisationExterne;
    /** Personnes autorisées à dépasser la capacité (EX-07). */
    @ElementCollection(fetch = FetchType.EAGER)
    private Set<String> derogations = new HashSet<>();

    protected OffreEncadree() {
    }

    public OffreEncadree(TypeOffre type, String titre, String domaine, String session, double credits,
                         int capacite, int creditsMinimum, int delaiReponseJours,
                         String responsableId, String responsableNom) {
        if (type == null || creditsMinimum < 0 || delaiReponseJours < 0) {
            throw new RequeteInvalideException("Offre incomplète : vérifiez le type, les crédits minimaux et le délai.");
        }
        CodeSession.lire(session);
        verifier(titre, domaine, credits, capacite);
        this.type = type;
        this.titre = titre;
        this.domaine = domaine;
        this.session = session;
        this.credits = credits;
        this.capacite = capacite;
        this.creditsMinimum = creditsMinimum;
        this.delaiReponseJours = delaiReponseJours;
        this.responsableId = responsableId;
        this.responsableNom = responsableNom;
    }

    public int placesRestantes() {
        return Math.max(0, capacite - placesPrises);
    }

    public boolean estAdmissible(ProfilEtudiant profil) {
        return profil.getCreditsAcquis() >= creditsMinimum;
    }

    public boolean peutEtreModifieePar(String personneId) {
        return responsableId.equals(personneId);
    }

    public boolean aDerogation(String etudiantId) {
        return derogations.contains(etudiantId);
    }

    public void accorderDerogation(String etudiantId) {
        derogations.add(etudiantId);
    }

    /** Occupe une place à l'acceptation d'une demande. Une dérogation permet de dépasser la capacité. */
    public void prendrePlace(String etudiantId) {
        if (placesRestantes() == 0 && !aDerogation(etudiantId)) {
            throw new TransitionInterditeException("Toutes les places de cette offre sont prises (" + capacite + ").");
        }
        placesPrises++;
    }

    public void changerEtat(EtatOffre suivant) {
        if (!etat.peutPasserA(suivant)) {
            throw new TransitionInterditeException("Une offre " + etat + " ne peut pas devenir " + suivant + ".");
        }
        etat = suivant;
    }

    /** Dès qu'une demande est acceptée, les crédits sont figés et la capacité ne descend pas sous les places prises. */
    public void modifier(String nouveauTitre, String nouveauDomaine, double nouveauxCredits, int nouvelleCapacite) {
        verifier(nouveauTitre, nouveauDomaine, nouveauxCredits, nouvelleCapacite);
        if (placesPrises > 0 && nouveauxCredits != credits) {
            throw new TransitionInterditeException("Les crédits ne changent plus après une première demande acceptée.");
        }
        if (nouvelleCapacite < placesPrises) {
            throw new TransitionInterditeException("La capacité ne peut pas descendre sous " + placesPrises + " place(s) prise(s).");
        }
        titre = nouveauTitre;
        domaine = nouveauDomaine;
        credits = nouveauxCredits;
        capacite = nouvelleCapacite;
    }

    private static void verifier(String titre, String domaine, double credits, int capacite) {
        if (titre == null || titre.isBlank() || domaine == null || domaine.isBlank() || credits < 0 || capacite < 0) {
            throw new RequeteInvalideException("Offre incomplète : titre, domaine, crédits et capacité sont requis.");
        }
        TexteLibre.verifier(titre);
        TexteLibre.verifier(domaine);
    }

    public void marquerOrganisationExterne() {
        organisationExterne = true;
    }

    public UUID getId() { return id; }
    public TypeOffre getType() { return type; }
    public String getTitre() { return titre; }
    public String getDomaine() { return domaine; }
    public String getSession() { return session; }
    public double getCredits() { return credits; }
    public int getCapacite() { return capacite; }
    public int getPlacesPrises() { return placesPrises; }
    public int getCreditsMinimum() { return creditsMinimum; }
    public int getDelaiReponseJours() { return delaiReponseJours; }
    public EtatOffre getEtat() { return etat; }
    public String getResponsableId() { return responsableId; }
    public String getResponsableNom() { return responsableNom; }
    public boolean isOrganisationExterne() { return organisationExterne; }
}

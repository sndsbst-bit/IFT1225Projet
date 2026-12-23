package ca.umontreal.boussole.planification;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"etudiantId", "session"}))
public class PlanDeSession {

    @Id
    private UUID id = UUID.randomUUID();
    @Version
    private Long version;
    private String etudiantId;
    private String session;
    @Enumerated(EnumType.STRING)
    private StatutPlan statut = StatutPlan.BROUILLON;
    private boolean consequenceTempsPartielAcceptee;
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "plan_id")
    @OrderBy("ajouteLe")
    private List<ElementPlan> elements = new ArrayList<>();

    protected PlanDeSession() {
    }

    public PlanDeSession(String etudiantId, String session) {
        this.etudiantId = etudiantId;
        this.session = session;
    }

    /** Copie de travail : on vérifie le plan candidat sans toucher au plan conservé. */
    public PlanDeSession candidatAvec(ElementPlan element) {
        PlanDeSession candidat = new PlanDeSession(etudiantId, session);
        candidat.elements.addAll(elements);
        candidat.elements.add(element);
        return candidat;
    }

    public PlanDeSession candidatSans(UUID elementId) {
        PlanDeSession candidat = new PlanDeSession(etudiantId, session);
        elements.stream().filter(e -> !e.getId().equals(elementId)).forEach(candidat.elements::add);
        return candidat;
    }

    /** Toute modification annule la confirmation : le plan confirmé n'est plus celui qui a été vérifié. */
    public void ajouter(ElementPlan element) {
        elements.add(element);
        rouvrir();
    }

    public void retirer(UUID elementId) {
        elements.removeIf(e -> e.getId().equals(elementId));
        rouvrir();
    }

    private void rouvrir() {
        statut = StatutPlan.BROUILLON;
        consequenceTempsPartielAcceptee = false;
    }

    public void confirmer(boolean consequenceAcceptee) {
        statut = StatutPlan.CONFIRME;
        consequenceTempsPartielAcceptee = consequenceAcceptee;
    }

    public double totalCredits() {
        return elements.stream().filter(ElementPlan::estCredite).mapToDouble(ElementPlan::getCredits).sum();
    }

    public List<String> sectionsChoisies() {
        return elements.stream().map(ElementPlan::getSectionId).filter(s -> s != null).toList();
    }

    public List<String> siglesPrevus() {
        return elements.stream().filter(ElementPlan::estCours).map(ElementPlan::getSigle).toList();
    }

    public boolean contientCours(String sigle) {
        return siglesPrevus().contains(sigle);
    }

    public Optional<ElementPlan> element(UUID elementId) {
        return elements.stream().filter(e -> e.getId().equals(elementId)).findFirst();
    }

    public UUID getId() { return id; }
    public String getEtudiantId() { return etudiantId; }
    public String getSession() { return session; }
    public StatutPlan getStatut() { return statut; }
    public boolean isConsequenceTempsPartielAcceptee() { return consequenceTempsPartielAcceptee; }
    public List<ElementPlan> getElements() { return List.copyOf(elements); }
}

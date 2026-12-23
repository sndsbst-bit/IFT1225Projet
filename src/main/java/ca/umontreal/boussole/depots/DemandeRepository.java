package ca.umontreal.boussole.depots;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.demandes.Demande;
import ca.umontreal.boussole.demandes.EtatDemande;

public interface DemandeRepository extends JpaRepository<Demande, UUID> {
    List<Demande> findByEtatIn(Collection<EtatDemande> etats);

    List<Demande> findByEtudiantIdOrderByEnvoyeeLeDesc(String etudiantId);

    List<Demande> findByOffreIdIn(Collection<UUID> offreIds);

    List<Demande> findByOffreIdAndEtatIn(UUID offreId, Collection<EtatDemande> etats);

    List<Demande> findTop10ByOffreIdAndEtatInOrderByRepondueLeDesc(UUID offreId, Collection<EtatDemande> etats);

    long countByOffreIdAndEtatIn(UUID offreId, Collection<EtatDemande> etats);

    boolean existsByEtudiantIdAndOffreIdAndEtatIn(String etudiantId, UUID offreId, Collection<EtatDemande> etats);
}

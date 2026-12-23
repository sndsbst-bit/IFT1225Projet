package ca.umontreal.boussole.depots;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.planification.PlanDeSession;

public interface PlanRepository extends JpaRepository<PlanDeSession, UUID> {
    Optional<PlanDeSession> findByEtudiantIdAndSession(String etudiantId, String session);

    List<PlanDeSession> findByEtudiantId(String etudiantId);

    List<PlanDeSession> findBySession(String session);
}

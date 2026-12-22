package ca.umontreal.boussole.depots;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.catalogue.Repere;

public interface RepereRepository extends JpaRepository<Repere, UUID> {
    List<Repere> findByCible(String cible);
}

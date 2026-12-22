package ca.umontreal.boussole.depots;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.echeances.Echeance;
import ca.umontreal.boussole.echeances.TypeEcheance;

public interface EcheanceRepository extends JpaRepository<Echeance, String> {
    List<Echeance> findBySession(String session);

    Optional<Echeance> findBySessionAndType(String session, TypeEcheance type);
}

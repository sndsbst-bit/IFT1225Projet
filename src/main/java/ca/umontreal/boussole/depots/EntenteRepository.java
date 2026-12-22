package ca.umontreal.boussole.depots;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.demandes.Entente;
import ca.umontreal.boussole.demandes.EtatEntente;

public interface EntenteRepository extends JpaRepository<Entente, UUID> {
    Optional<Entente> findByDemandeId(UUID demandeId);

    List<Entente> findByEtat(EtatEntente etat);
}

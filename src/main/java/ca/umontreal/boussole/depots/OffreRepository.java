package ca.umontreal.boussole.depots;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.catalogue.EtatOffre;
import ca.umontreal.boussole.catalogue.OffreEncadree;

public interface OffreRepository extends JpaRepository<OffreEncadree, UUID> {
    List<OffreEncadree> findByEtatOrderByTitre(EtatOffre etat);

    List<OffreEncadree> findByResponsableId(String responsableId);
}

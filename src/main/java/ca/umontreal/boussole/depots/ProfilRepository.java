package ca.umontreal.boussole.depots;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.profil.ProfilEtudiant;

public interface ProfilRepository extends JpaRepository<ProfilEtudiant, String> {
}

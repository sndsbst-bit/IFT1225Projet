package ca.umontreal.boussole.depots;

import org.springframework.data.jpa.repository.JpaRepository;

import ca.umontreal.boussole.cache.ReponseEnCache;

public interface ReponseEnCacheRepository extends JpaRepository<ReponseEnCache, String> {
}

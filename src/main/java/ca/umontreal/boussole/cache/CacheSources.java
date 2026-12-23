package ca.umontreal.boussole.cache;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Component;

import ca.umontreal.boussole.depots.ReponseEnCacheRepository;

/** Garde la dernière réponse de chaque source, même périmée : elle sert de repli si la source tombe (EX-17). */
@Component
public class CacheSources {

    private final ReponseEnCacheRepository depot;
    private final Clock horloge;

    public CacheSources(ReponseEnCacheRepository depot, Clock horloge) {
        this.depot = depot;
        this.horloge = horloge;
    }

    public ReponseEnCache enregistrer(String cle, String source, String json) {
        ReponseEnCache reponse = new ReponseEnCache(cle, source, json, LocalDateTime.now(horloge));
        depot.save(reponse);
        return reponse;
    }

    public Optional<ReponseEnCache> relire(String cle) {
        return depot.findById(cle);
    }
}

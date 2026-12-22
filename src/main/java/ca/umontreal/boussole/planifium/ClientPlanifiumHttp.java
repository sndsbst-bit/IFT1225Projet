package ca.umontreal.boussole.planifium;

import java.time.Duration;
import java.util.Map;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import ca.umontreal.boussole.commun.IntrouvableException;
import ca.umontreal.boussole.commun.RequeteInvalideException;
import ca.umontreal.boussole.config.ParametresBoussole;

@Component
public class ClientPlanifiumHttp implements ClientPlanifium {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ClientPlanifiumHttp.class);
    /** Après une panne, on n'attend pas le délai complet à chaque clic : on réessaie après cette pause. */
    private static final Duration PAUSE_APRES_PANNE = Duration.ofSeconds(20);

    private final RestClient client;
    private volatile long reprendreA = System.nanoTime();
    private volatile boolean panneSimulee;

    public ClientPlanifiumHttp(ParametresBoussole parametres) {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(parametres.planifium().delaiMaxMs());
        fabrique.setReadTimeout(parametres.planifium().delaiMaxMs());
        this.client = RestClient.builder().baseUrl(parametres.planifium().urlBase()).requestFactory(fabrique).build();
    }

    @Override
    public String get(String chemin, Map<String, String> parametres) {
        return appeler(chemin, () -> client.get()
                .uri(uri -> {
                    uri.path(chemin);
                    parametres.keySet().forEach(cle -> uri.queryParam(cle, "{" + cle + "}"));
                    return uri.build(parametres);
                })
                .accept(MediaType.APPLICATION_JSON)
                .retrieve().body(String.class));
    }

    @Override
    public String post(String chemin, String corpsJson) {
        return appeler(chemin, () -> client.post().uri(chemin)
                .contentType(MediaType.APPLICATION_JSON).body(corpsJson)
                .retrieve().body(String.class));
    }

    /** Mode démonstration : montre le repli sur les copies datées sans couper le réseau. */
    public void simulerPanne(boolean active) {
        panneSimulee = active;
        reprendreA = System.nanoTime();
    }

    public boolean isPanneSimulee() {
        return panneSimulee;
    }

    private String appeler(String chemin, Supplier<String> appel) {
        if (panneSimulee || System.nanoTime() - reprendreA < 0) {
            throw new SourceIndisponibleException("Planifium ne répond pas.", null);
        }
        try {
            return appel.get();
        } catch (HttpClientErrorException.NotFound e) {
            throw new IntrouvableException("Introuvable dans Planifium : " + chemin);
        } catch (HttpClientErrorException.TooManyRequests e) {
            throw panne(chemin, e);
        } catch (HttpClientErrorException e) {
            throw new RequeteInvalideException("Planifium a refusé la requête (" + e.getStatusCode().value() + ").");
        } catch (RestClientException e) {
            throw panne(chemin, e);
        }
    }

    private SourceIndisponibleException panne(String chemin, Exception cause) {
        JOURNAL.warn("Planifium indisponible pour {} : {}", chemin, cause.getMessage());
        reprendreA = System.nanoTime() + PAUSE_APRES_PANNE.toNanos();
        return new SourceIndisponibleException("Planifium ne répond pas.", cause);
    }
}

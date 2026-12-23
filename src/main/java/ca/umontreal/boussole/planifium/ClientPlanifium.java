package ca.umontreal.boussole.planifium;

import java.util.Map;

/** Transport HTTP vers Planifium, séparé du mapping pour tester l'adaptateur sans réseau. */
public interface ClientPlanifium {

    /** Lève SourceIndisponibleException en cas de panne, de délai dépassé ou d'erreur 5xx. */
    String get(String chemin, Map<String, String> parametres);

    String post(String chemin, String corpsJson);
}

package ca.umontreal.boussole.regles;

import java.util.List;
import java.util.Set;

/** Une règle du programme ou du règlement (patron Stratégie). Ajouter une règle = ajouter une classe. */
public interface Regle {

    String code();

    Set<Operation> operations();

    List<Verdict> evaluer(ContexteVerification contexte);
}

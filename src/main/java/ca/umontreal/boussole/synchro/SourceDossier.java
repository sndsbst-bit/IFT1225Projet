package ca.umontreal.boussole.synchro;

/** Source du dossier officiel. L'implémentation lit un fichier ; un vrai accès à Synchro remplacerait cette classe. */
public interface SourceDossier {
    DossierImporte lireDossier(String contenu);
}

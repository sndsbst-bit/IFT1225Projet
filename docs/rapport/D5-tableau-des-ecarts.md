# D5 : tableau des écarts

Chaque ligne donne ce que la conception de la phase 2 prévoyait, ce que le code fait, la raison, et ce qui a été corrigé.

## Écarts annoncés à la validation de la pile

| # | La conception prévoyait | Le code fait | Raison | Corrigé |
| --- | --- | --- | --- | --- |
| E1 | Authentification UdeM (OIDC, Spring Security) | Comptes de démonstration avec un rôle. L'en-tête X-Compte identifie l'appelant ; les services appliquent les droits. | Aucun accès au service d'authentification de l'UdeM. | Conception (A3, B1) |
| E2 | Synchro lu par une API REST | ReleveFichierAdapter lit un relevé JSON fourni par la personne, derrière la même interface SourceDossier. | L'API de Synchro était une hypothèse. | Conception (A3, B1, B2) |
| E3 | Notificateur par courriel SMTP | Notifications conservées et affichées dans l'application. | Aucun service hébergé de plus ; les rappels restent vérifiables. | Conception (A3, B1), T15 |
| E4 | Calendrier lu en iCal | Dates limites dans application.yml. Elles sont illustratives. | Un fichier suffit pour appliquer la règle ; les dates exactes restent à confirmer. | Conception (A3, B1) |
| E5 | Application web React et TypeScript | HTML, CSS et JavaScript sans framework. | Reprise de l'interface du prototype ; aucune étape de construction côté navigateur. | Conception (A3, B1) |

## Règles et services

| # | La conception prévoyait | Le code fait | Raison | Corrigé |
| --- | --- | --- | --- | --- |
| E6 | Regle.evaluer(plan, profil, programme) | Regle.evaluer(ContexteVerification) | Les trois paramètres ne suffisaient pas : il manquait les cours, les sections, l'offre visée et les cours prévus avant. | Conception (B2) |
| E7 | Une règle s'applique à tout plan | Regle.operations() indique si la règle vaut pour un ajout, un retrait, une confirmation, une demande… | RegleEcheance ne peut pas donner le même verdict pour un ajout et pour un retrait. | Conception (B2) : énumération Operation |
| E8 | 7 règles ; aucune pour un cours complet, pourtant testé en T09 | RegleCapaciteCours ajoutée | Règle oubliée : un cours donne un avertissement daté, une offre encadrée un refus ferme. | Conception (B2) |
| E9 | Crédits minimaux d'une offre vérifiés dans OffreEncadree seulement | RegleAdmissibiliteOffre ajoutée | T22 attend un verdict expliqué, pas un booléen. | Conception (B2) |
| E10 | Les services renvoient List&lt;Verdict&gt; | ResultatPlanification et ResultatDemande : verdicts, et indication claire que le changement est fait ou non | Avec un avertissement seul, on ne savait pas si le plan avait changé (temps partiel, retrait avec frais). | Conception (B2) |
| E11 | Deux règles appellent chacune Planifium | Un seul appel, partagé par ContexteVerification | Le même calcul était demandé deux fois à chaque ajout. | Conception (B2) |
| E12 | verifierPlan() reçoit les sections, pas les cours | Paramètre sigles ajouté ; méthode rechercherCours() ajoutée | Un cours sans section choisie n'était pas vérifié ; aucune méthode ne permettait la recherche libre. | Conception (B2) |
| E13 | Aucun contrôle du plafond quand un projet est approuvé | deciderEntente() revérifie le plafond et refuse un second projet | Défaut trouvé dans le prototype : un plan pouvait atteindre 21 crédits pour un plafond de 18. | Code et conception ; T31 |
| E14 | proposerEntente() puis deciderEntente() | soumettreEntente() ajoutée entre les deux | Aucune méthode ne menait à l'état SOUMISE_CONSEIL, que T21 exige. | Conception (B2) |
| E15 | EX-09 et T14 ne décrivent que l'ajout | Retrait libre, puis avec accord explicite, puis refusé après la limite d'abandon | Le cas « retirer un cours » n'avait pas de résultat attendu. | Conception (B3) : T26, T27 |

## Données

| # | La conception prévoyait | Le code fait | Raison | Corrigé |
| --- | --- | --- | --- | --- |
| E16 | Cours, Programme et Section conservés en base | Seul le JSON brut daté est conservé (ReponseEnCache) ; les objets sont reconstruits à la lecture | Une seule copie à garder à jour, et le format de Planifium peut changer sans migration. | Conception (B2, B4) |
| E17 | coursReussis : Set&lt;String&gt; | Set&lt;CoursReussi&gt; (sigle et crédits) | Sans les crédits, la progression dépendait de Planifium même pour un dossier importé. | Conception (B2) |
| E18 | calculerProgression() renvoie Map&lt;String, Double&gt; | List&lt;ProgressionBloc&gt; : requis, minimum sûr, maximum possible | Un seul nombre par bloc ne peut pas exprimer la fourchette d'EX-01. | Conception (B2) |
| E19 | Demande sans date de réponse, ni trace du rappel, ni historique | repondueLe, rappelEnvoye et historique ajoutés | Nécessaires à la médiane d'EX-11, au rappel unique d'EX-10 et à la conservation des états. | Conception (B2) |
| E20 | Dérogation prévue par T10, sans place dans le modèle | OffreEncadree.derogations et placesPrises | Donnée oubliée. | Conception (B2) |
| E21 | État DEMANDE d'un élément de plan ; échéance FIN_TRIMESTRE | Retirés | Un projet entre dans le plan seulement à l'approbation ; aucune règle n'utilisait la fin du trimestre. | Conception (B2) |
| E22 | Personnes identifiées par UUID | Identifiant de compte (texte) | Conséquence des comptes de démonstration. | Conception (B2) |
| E23 | PlanifiumAdapter fait l'appel, le choix de la copie et la traduction | Trois classes : ClientPlanifiumHttp, PlanifiumAdapter, LecteurPlanifium | Il fallait tester la traduction et le repli sans réseau. | Conception (B2) |

## Ce que la vraie API Planifium a révélé

| # | La conception prévoyait | Le code fait | Raison | Corrigé |
| --- | --- | --- | --- | --- |
| E24 | IFT3395 exige IFT2015 ; IFT2015 exige IFT1025 (jeu D3) | Planifium exige IFT2125, MAT1600 et (MAT1978, ou MAT1720 et STT1700) pour IFT3395 ; IFT1025 et IFT1065 pour IFT2015 | Le jeu D3 était fictif. Il reste pour les règles ; l'adaptateur est testé sur des extraits de vraies réponses. | Conception (B3, § 5.2) |
| E25 | Bloc « Choix » : liste de cours acceptés | Liste vide dans Planifium : Bloc.pourraitAccepter() donne A_VERIFIER | On ne peut pas affirmer qu'un cours y compte. Un cours IFT hors liste reste hors programme. | Conception (B2) |
| E26 | Segments nommés « 01 » (guide) | Les parcours citent « segment 01 » : on compare seulement les numéros | Le guide et l'API diffèrent. | Code |
| E27 | 6 types d'exigences | Les types program, gpa et when deviennent des conditions à vérifier | Ils manquaient dans l'arbre Exigence ; les ignorer aurait caché une condition. | Conception (B2) |
| E28 | Groupes de TP au choix (missing_choices) non prévus | Verdict A_VERIFIER qui nomme le cours | Boussole ne permet pas encore de choisir le groupe. | Conception (B4) ; limite connue |
| E29 | En panne, chaque appel attend le délai complet | Pause de 20 secondes après une panne, puis nouvel essai | Un ajout faisait plusieurs appels, donc plusieurs attentes. | Code |

## Cas de test corrigés ou ajoutés

| # | La conception prévoyait | Le code fait | Raison | Corrigé |
| --- | --- | --- | --- | --- |
| E30 | T01 : maximum possible plus élevé pour chaque bloc, même avec un plan vide | Il augmente seulement avec un cours prévu ou un cours réussi qui pourrait compter au choix | Résultat attendu faux : rien ne justifie un écart quand tout est rattaché. | Conception (B3) |
| E31 | T16 : délai habituel de 12 jours affiché pour P2 | « Pas encore de délai habituel » sous 3 réponses | Contredisait la règle d'EX-11 et T20. | Conception (B3) |
| E32 | T19 : P4 répond après 2 jours | Retiré du test ; une personne répond | La réponse simulée n'existait que dans le prototype. | Conception (B3) |
| E33 | T24 : ajout sans catalogue, crédits non précisés | 3 crédits supposés, mention « non vérifiable » | Le plafond doit s'appliquer même quand les crédits sont inconnus. | Conception (B3) |
| E34 | 25 cas de test | 7 cas ajoutés : T26 à T32 | Retrait, droits, relevé d'une autre personne, plafond à l'approbation, transitions d'une offre. | Conception (B3) |

## Après la première implémentation

| # | La conception prévoyait | Le code fait | Raison | Corrigé |
| --- | --- | --- | --- | --- |
| E35 | Préalables lus dans requirements de Planifium | Si requirements est nul, le texte brut requirement_text est affiché | L'API a cessé de fournir l'analyse structurée : le détail affichait « aucun ». | Code |
| E36 | Une copie de moins de 24 h est fraîche | Une copie datée du futur est aussi redemandée | Après « Tout réinitialiser », l'horloge recule et la copie n'était plus rafraîchie. | Code |

// Appels à l'API REST de Boussole. L'identité de l'appelant accompagne chaque requête.

let compte = null;

export function utiliserCompte(id) {
  compte = id;
}

export class ErreurApi extends Error {}

/**
 * Une règle qui refuse un changement répond 422 avec des verdicts : ce n'est pas une panne,
 * la réponse est donc renvoyée normalement. Les autres erreurs lèvent ErreurApi.
 */
async function appeler(methode, chemin, corps) {
  let rep;
  try {
    rep = await fetch(`/api${chemin}`, {
      method: methode,
      headers: { ...(compte && { "X-Compte": compte }), ...(corps && { "Content-Type": "application/json" }) },
      body: corps && JSON.stringify(corps),
    });
  } catch {
    throw new ErreurApi("Le serveur de Boussole ne répond pas.");
  }
  const contenu = rep.status === 204 ? null : await rep.json().catch(() => null);
  if (rep.ok || rep.status === 422) return contenu;
  throw new ErreurApi(contenu?.message ?? `Erreur inattendue (${rep.status}).`);
}

const get = (chemin, params) => appeler("GET", params ? `${chemin}?${new URLSearchParams(params)}` : chemin);
const post = (chemin, corps = {}) => appeler("POST", chemin, corps);

export const contexte = () => get("/contexte");
export const avancer = () => post("/demo/avancer");
export const simulerPanne = (active) => post("/demo/panne", { active });
export const reinitialiser = () => post("/demo/reinitialiser");
export const notifications = () => get("/notifications");

export const chercher = (params) => get("/offre", params);
export const cours = (sigle, session) => get(`/cours/${encodeURIComponent(sigle)}`, { session });

export const plan = (session) => get("/plans", { session });
export const ajouterCours = (planId, sigle, sectionId) => post(`/plans/${planId}/elements`, { sigle, sectionId });
export const ajouterActivite = (planId, offreId) => post(`/plans/${planId}/elements`, { offreId });
export const retirer = (planId, elementId, consequenceAcceptee) =>
  appeler("DELETE", `/plans/${planId}/elements/${elementId}?consequenceAcceptee=${consequenceAcceptee}`);
export const confirmer = (planId, consequenceAcceptee) => post(`/plans/${planId}/confirmation`, { consequenceAcceptee });

export const profil = () => get("/profil");
export const importer = (consentement, contenu) => post("/profil/import", { consentement, contenu });
export const saisir = (sigles) => post("/profil/saisie", { sigles });

export const demandes = () => get("/demandes");
export const envoyerDemande = (offreId, message) => post("/demandes", { offreId, message });
export const relancer = (id) => post(`/demandes/${id}/relance`);
export const rediriger = (id, offreId) => post(`/demandes/${id}/redirection`, { offreId });
export const repondre = (id, accepte, motif) => post(`/demandes/${id}/reponse`, { accepte, motif });
export const proposerEntente = (id, sujet) => post(`/demandes/${id}/entente`, { sujet });
export const soumettreEntente = (id) => post(`/ententes/${id}/soumission`);
export const deciderEntente = (id, accepte, motif) => post(`/ententes/${id}/decision`, { accepte, motif });
export const mesOffres = () => get("/offres/miennes");
export const retirerOffre = (id) => appeler("DELETE", `/offres/${id}`);

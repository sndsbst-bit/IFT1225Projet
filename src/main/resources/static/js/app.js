// Interface de Boussole : affiche ce que l'API calcule et relaie les actions. Aucune règle n'est évaluée ici.

import * as API from "./api.js";

const $ = (id) => document.getElementById(id);
const etat = { contexte: null, compte: null, onglet: "cours", plan: null, profil: null, demandes: [], recherche: null, details: new Map() };

// ---------- Affichage ----------

/** Tout texte venu du serveur ou d'une personne passe par ici avant d'entrer dans la page. */
const e = (t) => String(t ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
const nombre = (n) => String(n).replace(".", ",");
const pluriel = (n, mot) => `${nombre(n)} ${mot}${n > 1 ? "s" : ""}`;
const jour = (iso) => (iso ? new Date(`${iso.slice(0, 10)}T12:00`).toLocaleDateString("fr-CA", { day: "numeric", month: "long", year: "numeric" }) : "");
const etiquette = (texte, classe = "") => `<span class="etiquette ${classe}">${e(texte)}</span>`;
const bouton = (action, id, texte, options = {}) =>
  `<button class="btn ${options.principal ? "btn-principal" : ""}" data-action="${action}" data-id="${e(id)}" ${options.autre ? `data-autre="${e(options.autre)}"` : ""} ${options.inactif ? "disabled" : ""}>${e(texte)}</button>`;

const SYMBOLES = { RESPECTEE: "✓", AVERTISSEMENT: "⚠", BLOQUANTE: "✗", A_VERIFIER: "?", NON_VERIFIABLE: "–" };
const ORDRE = ["BLOQUANTE", "A_VERIFIER", "NON_VERIFIABLE", "AVERTISSEMENT", "RESPECTEE"];

function message(titre, type, verdicts = [], suite = "") {
  const lignes = [...verdicts].sort((a, b) => ORDRE.indexOf(a.statut) - ORDRE.indexOf(b.statut))
    .map((v) => `<li>${SYMBOLES[v.statut]} ${e(v.message)}</li>`).join("");
  $("message").innerHTML = titre
    ? `<div class="boite ${type}"><strong>${e(titre)}</strong>${lignes && `<ul class="verdicts">${lignes}</ul>`}${suite}</div>` : "";
  if (titre) $("message").scrollIntoView({ block: "nearest" });
}

function rendreEntete() {
  const c = etat.contexte;
  $("date").textContent = jour(c.aujourdhui);
  $("session").textContent = `session ${c.session}`;
  $("outils-demo").hidden = !c.demo;
  $("panne").textContent = c.panneSimulee ? "Rétablir Planifium" : "Simuler une panne de Planifium";
  const prochaine = c.echeances.find((x) => x.date >= c.aujourdhui);
  $("bandeau-echeance").textContent = !prochaine ? ""
    : prochaine.type === "MODIFICATION_SANS_FRAIS" ? `Modification sans frais jusqu'au ${jour(prochaine.date)}. Ensuite : ${prochaine.consequence}`
    : `Ajouts terminés. Abandon possible jusqu'au ${jour(prochaine.date)} : ${prochaine.consequence}`;
  const p = etat.profil;
  $("resume-profil").textContent = p
    ? `Programme ${p.programmeId} · ${pluriel(p.creditsAcquis, "crédit")} acquis · dossier ${p.verifie ? "vérifié" : "non vérifié"}` : "";
}

function rendreCours(c) {
  const prevu = etat.plan.elements.some((x) => x.sigle === c.sigle);
  const d = etat.details.get(c.sigle);
  const sections = (d?.sections ?? []).map((s) => `
    <div class="section"><div><strong>Section ${e(s.nom)}</strong>
      ${s.placesRestantes === null ? etiquette("places inconnues") : etiquette(s.complete ? "complet" : `${s.placesRestantes} places sur ${s.capacite}`, s.complete ? "complet" : "")}
      <ul>${s.horaire.map((h) => `<li>${e(h)}</li>`).join("") || "<li>Sans horaire fixe</li>"}</ul>
      <span class="aide">Places au ${jour(s.placesDu)}</span></div>
      ${bouton("ajouter-cours", c.sigle, prevu ? "Dans le plan" : "Ajouter", { autre: s.id, inactif: prevu })}</div>`).join("");
  const detail = !d ? "" : `<div class="detail">
      <p>${e(d.description) || "Aucune description."}</p>
      <p><strong>Préalables :</strong> ${e(d.prealables ?? "aucun")}</p>
      ${d.aVerifier.length ? `<p>${etiquette("à vérifier", "mention")} ${e(d.aVerifier.join(" ; "))}</p>` : ""}
      ${sections || `<p>Aucun horaire publié pour ${e(etat.contexte.session)}.</p>${bouton("ajouter-cours", c.sigle, prevu ? "Dans le plan" : "Ajouter sans section", { inactif: prevu })}`}
    </div>`;
  return `<div class="element colonne"><div class="haut"><div>
      <div class="titre">${e(c.sigle)} : ${e(c.titre)}</div>
      <div class="details">${etiquette(`${nombre(c.credits)} cr.`)}${c.bloc ? etiquette(c.bloc) : etiquette("hors des blocs nommés", "hors")}
        ${c.dejaReussi ? etiquette("déjà réussi", "ok") : ""}${etiquette(pluriel(c.sections.length, "section"))}</div></div>
      ${bouton("detail", c.sigle, d ? "Fermer" : "Voir le détail")}</div>${detail}</div>`;
}

function rendreOffre(o) {
  if (!o.exigeDemande) {
    const prevu = etat.plan.elements.some((x) => x.titre === o.titre);
    return `<div class="element"><div><div class="titre">${e(o.titre)}</div><div class="details">${etiquette("0 crédit", "zero")} Activité facultative</div></div>
      ${bouton("ajouter-activite", o.id, prevu ? "Dans le plan" : "Ajouter", { inactif: prevu })}</div>`;
  }
  const i = o.indicateur;
  return `<div class="element"><div><div class="titre">${e(o.titre)}</div><div class="details">${e(o.responsable)} · ${e(o.domaine)}<br>
      ${etiquette(`${nombre(o.credits)} cr.`)}${etiquette(i.placesRestantes ? pluriel(i.placesRestantes, "place") : "complet", i.placesRestantes ? "" : "complet")}${etiquette(`min. ${o.creditsMinimum} cr. acquis`)}<br>
      ${pluriel(i.demandesEnAttente, "demande")} en attente · ${i.delaiHabituelJours === null ? "pas encore de délai habituel" : `délai habituel de ${i.delaiHabituelJours} j`}</div></div>
      ${bouton("demander", o.id, "Envoyer une demande")}</div>`;
}

function rendreRecherche() {
  document.querySelectorAll(".onglet").forEach((b) => b.classList.toggle("actif", b.dataset.onglet === etat.onglet));
  $("recherche").placeholder = etat.onglet === "cours" ? "Sigle ou titre : IFT2255, IFT2, logiciel…" : "Titre, domaine ou personne…";
  $("zone-admissible").hidden = etat.onglet !== "projets";
  const r = etat.recherche;
  if (!r) {
    $("liste-offre").innerHTML = `<p class="vide">Cherchez un cours par son sigle ou son titre.</p>`;
    return;
  }
  const elements = etat.onglet === "cours" ? r.cours.map(rendreCours) : r.offres.map(rendreOffre);
  $("liste-offre").innerHTML = (r.avertissement ? `<div class="boite alerte">${e(r.avertissement)}</div>` : "")
    + (r.donneesDu ? `<p class="fraicheur">Données de Planifium copiées le ${jour(r.donneesDu)}.</p>` : "") + elements.join("");
}

function rendrePlan() {
  const p = etat.plan;
  $("plan").innerHTML = p.elements.map((x) => `<div class="element"><div><div class="titre">${e(x.sigle ? `${x.sigle} : ${x.titre}` : x.titre)}</div>
      <div class="details">${x.credite ? etiquette(`${nombre(x.credits)} cr.`) : etiquette(x.etat === "INTENTION" ? "intention" : "0 crédit", "zero")}
      ${x.sectionId ? etiquette(`section ${x.sectionId}`) : ""}${x.mention ? etiquette(x.mention, "mention") : ""}</div></div>
      ${!x.sigle && x.credite ? etiquette("approuvé", "ok") : bouton("retirer", x.id, "Retirer")}</div>`).join("")
    || `<p class="vide">Votre plan est vide.</p>`;
  const { seuilTempsPlein: seuil, plafondCredits: plafond } = etat.contexte;
  $("temps-plein").innerHTML = p.totalCredits < seuil
    ? `<div class="boite alerte"><strong>${pluriel(p.totalCredits, "crédit")} : sous le temps plein (${seuil})</strong>Il manque ${pluriel(seuil - p.totalCredits, "crédit")}.</div>`
    : `<div class="boite succes"><strong>${pluriel(p.totalCredits, "crédit")} : temps plein</strong>Plafond : ${plafond} crédits.</div>`;
  $("confirmer").textContent = p.statut === "CONFIRME" ? "Plan confirmé ✓" : "Confirmer le plan";
  $("confirmer").disabled = p.statut === "CONFIRME" || p.totalCredits === 0;
  const noms = { OBLIGATOIRE: "Cours obligatoires", OPTION: "Cours à option", CHOIX: "Cours au choix" };
  $("progression").innerHTML = p.progression.map((b) => {
    const pc = (n) => (b.requis ? (100 * n) / b.requis : 0);
    return `<div class="bloc"><div class="bloc-entete"><span>${noms[b.type]}</span><span>${nombre(b.minimumSur)} sûrs, ${nombre(b.maximumPossible)} possibles sur ${nombre(b.requis)}</span></div>
      <div class="barre"><div class="prevus" style="width:${pc(b.minimumSur)}%"></div><div class="acquis" style="width:${pc(b.maximumPossible - b.minimumSur)}%"></div></div></div>`;
  }).join("") || `<p class="vide">Structure du programme indisponible pour le moment.</p>`;
}

function rendreDossier() {
  const p = etat.profil;
  $("dossier").innerHTML = p.coursReussis.length
    ? `<p class="aide">${p.verifie ? `${etiquette("vérifié", "ok")} Relevé importé le ${jour(p.importeLe)}` : `${etiquette("non vérifié", "mention")} Saisie manuelle`} · ${pluriel(p.creditsAcquis, "crédit")}</p>
       <div class="details">${p.coursReussis.map((c) => etiquette(c.sigle)).join(" ")}</div>`
    : `<p class="vide">Aucun cours réussi. Importez votre relevé pour que les préalables soient vérifiés.</p>`;
}

const LIBELLES = {
  ENVOYEE: ["en attente", ""], RELANCEE: ["relancée", ""], ACCEPTEE: ["acceptée", "ok"], REFUSEE: ["refusée", "refus"],
  RETIREE: ["retirée", ""], EXPIREE: ["expirée", "refus"],
  PROPOSEE: ["entente proposée", "mention"], SOUMISE_CONSEIL: ["au conseil", "mention"], APPROUVEE: ["approuvée", "ok"],
};
const enAttente = (d) => d.etat === "ENVOYEE" || d.etat === "RELANCEE";

function rendreDemande(d, actions) {
  const etats = [d.etat, ...(d.entente ? [d.entente.etat] : [])].map((x, i) => etiquette((i && x === "REFUSEE" ? "entente " : "") + LIBELLES[x][0], LIBELLES[x][1])).join(" ");
  const delai = enAttente(d) ? `Réponse attendue au plus tard le ${jour(d.echeanceReponse)} (${pluriel(Math.max(0, d.joursRestants), "jour")})` : "";
  return `<div class="element colonne"><div class="haut"><div><div class="titre">${e(d.offreTitre)}</div>
      <div class="details">${etats} ${e(etat.compte.role === "ETUDIANT" ? d.responsable : d.etudiant)}<br>${delai}
      ${d.message && etat.compte.role !== "ETUDIANT" ? `<br>« ${e(d.message)} »` : ""}</div></div></div>
      <ul class="historique">${d.historique.map((h) => `<li>${jour(h.date)} : ${e(h.note)}</li>`).join("")}${d.entente?.motifRefus ? `<li>Conseil : ${e(d.entente.motifRefus)}</li>` : ""}</ul>
      <div class="actions">${actions}</div></div>`;
}

function rendreDemandes() {
  $("demandes").innerHTML = etat.demandes.map((d) => {
    let actions = "";
    if (enAttente(d)) {
      actions = (d.relanceUtilisee ? "" : bouton("relancer", d.id, "Relancer (une seule fois)")) + bouton("rediriger", d.id, "Choisir une autre offre");
    } else if (d.entente?.etat === "PROPOSEE") {
      actions = bouton("soumettre-entente", d.entente.id, "Accepter et soumettre au conseil", { principal: true });
    }
    return rendreDemande(d, actions);
  }).join("") || `<p class="vide">Aucune demande. Voir l'onglet « Projets supervisés ».</p>`;
}

function rendreGestion(offres) {
  const conseil = etat.compte.role === "CONSEIL";
  $("titre-gestion").textContent = conseil ? "Ententes à décider" : "Demandes reçues";
  $("panneau-offres").hidden = conseil;
  $("demandes-recues").innerHTML = etat.demandes.map((d) => {
    let actions = "";
    if (conseil) {
      actions = bouton("approuver-entente", d.entente.id, "Approuver", { principal: true }) + bouton("refuser-entente", d.entente.id, "Refuser");
    } else if (enAttente(d)) {
      actions = bouton("accepter-demande", d.id, "Accepter", { principal: true }) + bouton("refuser-demande", d.id, "Refuser");
    } else if (d.etat === "ACCEPTEE" && !d.entente) {
      actions = bouton("proposer-entente", d.id, "Proposer une entente", { principal: true });
    }
    return rendreDemande(d, actions);
  }).join("") || `<p class="vide">Rien à traiter.</p>`;
  $("mes-offres").innerHTML = offres.map((o) => `<div class="element"><div><div class="titre">${e(o.titre)}</div>
      <div class="details">${etiquette({ BROUILLON: "brouillon", EN_VALIDATION: "en validation", PUBLIEE: "publiée", RETIREE: "retirée" }[o.etat], o.etat === "PUBLIEE" ? "ok" : "")}${o.indicateur ? etiquette(`places libres : ${o.indicateur.placesRestantes} sur ${o.capacite}`) : ""}</div></div>
      ${o.etat === "PUBLIEE" ? bouton("retirer-offre", o.id, "Retirer l'offre") : ""}</div>`).join("");
}

// ---------- Chargement ----------

/** Les lectures se suivent : la première visite crée le profil, puis le plan. */
async function charger() {
  etat.contexte = await API.contexte();
  etat.compte ??= etat.contexte.comptes[0];
  API.utiliserCompte(etat.compte.id);
  const etudiant = etat.compte.role === "ETUDIANT";
  $("vue-etudiant").hidden = !etudiant;
  $("vue-gestion").hidden = etudiant;
  $("compte").innerHTML = etat.contexte.comptes.map((c) => `<option value="${e(c.id)}" ${c.id === etat.compte.id ? "selected" : ""}>${e(c.nom)}</option>`).join("");
  if (etudiant) {
    etat.profil = await API.profil();
    etat.plan = await API.plan(etat.contexte.session);
    etat.demandes = await API.demandes();
    rendrePlan();
    rendreDossier();
    rendreDemandes();
    if (etat.recherche && etat.onglet !== "cours") await chercher(); // les places ont pu changer
    else rendreRecherche();
  } else {
    etat.profil = null;
    etat.demandes = await API.demandes();
    rendreGestion(etat.compte.role === "ENCADRANT" ? await API.mesOffres() : []);
  }
  rendreEntete();
  $("notifications").innerHTML = (await API.notifications()).map((n) => `<li><span class="d">${jour(n.creeeLe)}</span><strong>${e(n.sujet)}</strong> ${e(n.corps)}</li>`).join("")
    || `<li class="vide">Aucune notification.</li>`;
}

async function ouvrirDetail(sigle) {
  etat.details.set(sigle, await API.cours(sigle, etat.contexte.session));
}

async function chercher() {
  const texte = $("recherche").value.trim();
  if (etat.onglet === "cours" && !texte) {
    etat.recherche = null;
  } else {
    $("liste-offre").innerHTML = `<p class="vide">Recherche en cours…</p>`;
    const types = { projets: "PROJET_SUPERVISE,POSTE_LABO,STAGE", activites: "SEMINAIRE,CONCOURS,ACTIVITE", cours: "" }[etat.onglet];
    try {
      etat.recherche = await API.chercher({ session: etat.contexte.session, texte, types, cours: etat.onglet === "cours",
        admissibles: etat.onglet === "projets" && $("admissibles").checked });
      etat.details.clear();
      if (etat.recherche.cours.length === 1) await ouvrirDetail(etat.recherche.cours[0].sigle).catch(() => {});
    } catch (err) {
      etat.recherche = null;
      rendreRecherche();
      throw err;
    }
  }
  rendreRecherche();
}

// ---------- Dialogue ----------

/** Demande un accord (case à cocher) ou un texte. Retourne null si la personne annule. */
function demander({ titre, texte, saisie = false, obligatoire = true }) {
  $("dialogue-titre").textContent = titre;
  $("dialogue-texte").textContent = texte;
  $("dialogue-case").hidden = saisie;
  $("dialogue-saisie").hidden = !saisie;
  $("dialogue-saisie").value = "";
  $("compris").checked = false;
  const valider = () => { $("dialogue-ok").disabled = saisie ? obligatoire && !$("dialogue-saisie").value.trim() : !$("compris").checked; };
  $("compris").onchange = $("dialogue-saisie").oninput = valider;
  valider();
  $("dialogue").returnValue = "";
  $("dialogue").showModal();
  return new Promise((ok) => {
    $("dialogue").onclose = () => ok($("dialogue").returnValue === "ok" ? (saisie ? $("dialogue-saisie").value.trim() : true) : null);
  });
}

const avertissements = (r) => r.verdicts.filter((v) => v.statut !== "RESPECTEE");
const bloquant = (r) => r.verdicts.some((v) => v.statut === "BLOQUANTE");
const textes = (r, ...codes) => r.verdicts.filter((v) => codes.includes(v.codeRegle) && v.statut !== "RESPECTEE").map((v) => v.message).join(" ");

// ---------- Actions ----------

function rapporterDemande(r, titre) {
  if (r.demande) {
    message(titre, "succes", avertissements(r), `Réponse attendue au plus tard le ${jour(r.demande.echeanceReponse)}.`);
  } else {
    const autres = r.equivalentes.map((o) => `<li>${e(o.titre)} (${e(o.responsable)})</li>`).join("");
    message("Demande refusée par une règle", "erreur", avertissements(r), autres && `Offres ouvertes :<ul>${autres}</ul>`);
  }
}

const actions = {
  async detail(sigle) {
    if (!etat.details.delete(sigle)) await ouvrirDetail(sigle);
    rendreRecherche();
    return false;
  },
  async "ajouter-cours"(sigle, sectionId) {
    const r = await API.ajouterCours(etat.plan.id, sigle, sectionId ?? null);
    message(r.applique ? `${sigle} est dans votre plan` : `${sigle} n'a pas été ajouté`, r.applique ? "succes" : "erreur", avertissements(r));
  },
  async "ajouter-activite"(id) {
    await API.ajouterActivite(etat.plan.id, id);
    message("Activité ajoutée : elle vaut 0 crédit", "succes");
  },
  async retirer(id) {
    let r = await API.retirer(etat.plan.id, id, false);
    if (!r.applique && !bloquant(r)) {
      if (!await demander({ titre: "Retirer ce cours avec frais ?", texte: textes(r, "ECHEANCE") })) return;
      r = await API.retirer(etat.plan.id, id, true);
    }
    message(r.applique ? "Retiré du plan" : "Retrait refusé", r.applique ? "succes" : "erreur", avertissements(r));
  },
  async demander(id) {
    const texte = await demander({ titre: "Votre message", texte: "Expliquez en quelques mots pourquoi ce projet vous intéresse.", saisie: true });
    if (texte !== null) rapporterDemande(await API.envoyerDemande(id, texte.slice(0, 250)), "Demande envoyée");
  },
  async relancer(id) {
    const d = await API.relancer(id);
    message("Relance envoyée", "succes", [], `Nouvelle échéance : ${jour(d.echeanceReponse)}.`);
  },
  async rediriger(id) {
    const actuelle = etat.demandes.find((d) => d.id === id);
    const r = await API.chercher({ session: etat.contexte.session, types: "PROJET_SUPERVISE", admissibles: true, cours: false });
    const choix = r.offres.filter((o) => o.id !== actuelle.offreId && o.indicateur.placesRestantes > 0);
    message(choix.length ? "Choisissez l'offre qui remplacera cette demande" : "Aucune autre offre ouverte", "rappel", [],
      `<div class="actions" style="justify-content:flex-start;margin-top:6px">${choix.map((o) => bouton("rediriger-vers", id, o.titre, { autre: o.id })).join("")}</div>`);
    return false;
  },
  async "rediriger-vers"(id, offreId) { rapporterDemande(await API.rediriger(id, offreId), "Demande redirigée"); },
  async "soumettre-entente"(id) { await API.soumettreEntente(id); message("Entente soumise au conseil de programme", "succes"); },
  async "accepter-demande"(id) { await API.repondre(id, true, null); message("Demande acceptée", "succes"); },
  async "refuser-demande"(id) {
    const motif = await demander({ titre: "Refuser la demande", texte: "Le motif est obligatoire. Il sera montré à la personne.", saisie: true });
    if (motif !== null) { await API.repondre(id, false, motif.slice(0, 250)); message("Demande refusée", "succes"); }
  },
  async "proposer-entente"(id) {
    const sujet = await demander({ titre: "Proposer une entente", texte: "Décrivez le sujet du projet.", saisie: true });
    if (sujet !== null) { await API.proposerEntente(id, sujet.slice(0, 250)); message("Entente proposée", "succes"); }
  },
  async "approuver-entente"(id) { await API.deciderEntente(id, true, null); message("Entente approuvée : le projet est dans le plan", "succes"); },
  async "refuser-entente"(id) {
    const motif = await demander({ titre: "Refuser l'entente", texte: "Le motif est obligatoire.", saisie: true });
    if (motif !== null) { await API.deciderEntente(id, false, motif.slice(0, 250)); message("Entente refusée", "succes"); }
  },
  async "retirer-offre"(id) {
    if (await demander({ titre: "Retirer l'offre ?", texte: "Les demandes en attente seront fermées. Une offre retirée ne peut pas être republiée." })) {
      await API.retirerOffre(id);
      message("Offre retirée", "succes");
    }
  },
};

/** Exécute une action, affiche l'erreur s'il y en a une, puis recharge ce que l'API conserve. */
async function executer(action, recharger = true) {
  document.body.style.cursor = "progress";
  try {
    if (await action() !== false && recharger) await charger();
  } catch (err) {
    if (!(err instanceof API.ErreurApi)) console.error(err);
    message(err instanceof API.ErreurApi ? err.message : "Erreur inattendue dans la page.", "erreur");
  } finally {
    document.body.style.cursor = "";
  }
}

async function confirmerPlan() {
  let r = await API.confirmer(etat.plan.id, false);
  if (!r.applique && !bloquant(r)) {
    if (!await demander({ titre: "Votre plan est sous le temps plein", texte: textes(r, "TEMPS_PLEIN") })) return;
    r = await API.confirmer(etat.plan.id, true);
  }
  message(r.applique ? "Plan confirmé. Prochaine étape : l'inscription dans Synchro." : "Confirmation refusée", r.applique ? "succes" : "erreur", avertissements(r));
}

function brancher() {
  document.body.addEventListener("click", (ev) => {
    const b = ev.target.closest("[data-action]");
    if (!b || b.disabled) return;
    b.disabled = true;
    executer(() => actions[b.dataset.action](b.dataset.id, b.dataset.autre)).finally(() => { b.disabled = false; });
  });
  document.querySelectorAll(".onglet").forEach((b) => b.addEventListener("click", () => {
    etat.onglet = b.dataset.onglet;
    $("recherche").value = "";
    message("");
    executer(chercher, false);
  }));
  $("form-recherche").addEventListener("submit", (ev) => { ev.preventDefault(); message(""); executer(chercher, false); });
  $("confirmer").addEventListener("click", () => executer(confirmerPlan));
  $("form-import").addEventListener("submit", (ev) => {
    ev.preventDefault();
    executer(async () => {
      const fichier = $("fichier-releve").files[0];
      if (!fichier) throw new API.ErreurApi("Choisissez d'abord un fichier de relevé.");
      const p = await API.importer($("consentement").checked, await fichier.text());
      message(`Relevé importé : ${p.coursReussis.length} cours réussis`, "succes");
      ev.target.reset();
    });
  });
  $("form-saisie").addEventListener("submit", (ev) => {
    ev.preventDefault();
    executer(async () => {
      await API.saisir($("saisie").value.split(/[,;\n]/).map((s) => s.trim()).filter(Boolean));
      message("Cours enregistrés, marqués « non vérifié »", "succes");
      ev.target.reset();
    });
  });
  $("compte").addEventListener("change", () => executer(() => {
    etat.compte = etat.contexte.comptes.find((c) => c.id === $("compte").value);
    etat.recherche = null;
    etat.onglet = "cours";
    $("recherche").value = "";
    message("");
  }));
  $("avancer").addEventListener("click", () => executer(async () => { await API.avancer(); message(""); }));
  $("panne").addEventListener("click", () => executer(async () => { await API.simulerPanne(!etat.contexte.panneSimulee); message(""); }));
  $("reinitialiser").addEventListener("click", () => executer(async () => {
    await API.reinitialiser();
    etat.recherche = null;
    etat.details.clear();
    message("Données de démonstration réinitialisées", "succes");
  }));
}

brancher();
executer(charger, false);

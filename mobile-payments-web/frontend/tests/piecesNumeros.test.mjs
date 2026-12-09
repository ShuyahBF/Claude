// Test des numéros d'enregistrement des pièces et de leur recherche (parties pures). Données FICTIVES.
const ok = (n, v) => { console.log((v ? "OK  " : "ECHEC ") + n); if (!v) process.exitCode = 1; };
const P = await import("../src/lib/piecesNumeros.js");
ok("préfixe facture", P.prefixePiece("Facture") === "FCT");
ok("préfixe reçu", P.prefixePiece("Reçu") === "RCU");
ok("préfixe inconnu", P.prefixePiece("Autre chose") === "PCE");
const a = P.numeroSuivant({}, "Facture", 2026);
ok("premier numéro", a.numero === "FCT-2026-000001");
const b = P.numeroSuivant(a.compteurs, "Facture", 2026);
ok("numéro suivant", b.numero === "FCT-2026-000002");
ok("compteur d'un autre type", P.numeroSuivant(b.compteurs, "Reçu", 2026).numero === "RCU-2026-000001");
ok("compteur d'une autre année", P.numeroSuivant(b.compteurs, "Facture", 2027).numero === "FCT-2027-000001");
ok("compteurs d'origine non modifiés", Object.keys(a.compteurs).length === 1 && a.compteurs["FCT-2026"] === 1);
const lignes = [
  { id: 1, quand: 1, montant: 7000, motif: "Consommables SAWALI", tiers: "tamara", pieces: [{ id: "p1", numero: "FCT-2026-000001", nom: "Facture" }] },
  { id: 2, quand: 2, montant: 1500, motif: "", tiers: "CAFE PYRAMIDE", pieces: [{ id: "p2", numero: "RCU-2026-000002", nom: "Reçu" }] },
  { id: 3, quand: 3, montant: 500, pieces: [] },
];
ok("recherche par numéro", P.piecesCorrespondant(lignes, "fct-2026").length === 1);
ok("recherche par préfixe", P.piecesCorrespondant(lignes, "RCU")[0].piece.id === "p2");
ok("recherche par motif sans accent", P.piecesCorrespondant(lignes, "consommables sawali").length === 1);
ok("recherche vide", P.piecesCorrespondant(lignes, "  ").length === 0);
ok("aucun résultat", P.piecesCorrespondant(lignes, "ZZZ").length === 0);

// ---- numérotation par le serveur ----
const an = (y, m = 5) => new Date(y, m, 10).getTime();
ok("analyse d'un numéro", JSON.stringify(P.analyserNumero("FCT-2026-000012")) === JSON.stringify({ prefixe: "FCT", annee: 2026, n: 12 }));
ok("numéro illisible", P.analyserNumero("abc") === null && P.analyserNumero(undefined) === null);
const anciennes = [
  { id: "a", quand: an(2026, 8), pieces: [{ id: "p3", nom: "Facture" }] },
  { id: "b", quand: an(2026, 2), pieces: [{ id: "p1", nom: "Facture" }, { id: "p2", nom: "Reçu" }] },
  { id: "c", quand: an(2025, 11), pieces: [{ id: "p0", nom: "Facture" }] },
  { id: "d", quand: an(2026, 4), pieces: [{ id: "p9", nom: "Facture", numero: "FCT-2026-000004" }] },
];
ok("plancher = plus grand numéro du téléphone", P.plancherLocal(anciennes, "FCT", 2026) === 4 && P.plancherLocal(anciennes, "RCU", 2026) === 0);
const plan = P.planNumerotation(anciennes);
const g26 = plan.find((g) => g.prefixe === "FCT" && g.annee === 2026);
ok("trois groupes (FCT 2026, RCU 2026, FCT 2025)", plan.length === 3);
ok("pièces classées de la plus ancienne à la plus récente", g26.pieces.map((x) => x.pieceId).join() === "p1,p3");
ok("le plancher du groupe est repris", g26.plancher === 4);
ok("l'année vient de la date du paiement", plan.some((g) => g.annee === 2025));
const apres = P.appliquerNumeros(anciennes, g26, ["FCT-2026-000005", "FCT-2026-000006"]);
ok("numéros inscrits dans les lignes", apres[1].pieces[0].numero === "FCT-2026-000005" && apres[0].pieces[0].numero === "FCT-2026-000006");
ok("autres pièces inchangées", apres[1].pieces[1].numero === undefined && apres[3] === anciennes[3]);
ok("plus rien à numéroter ensuite", P.planNumerotation(P.appliquerNumeros(P.appliquerNumeros(P.appliquerNumeros(apres, plan.find((g) => g.prefixe === "RCU"), ["RCU-2026-000001"]), plan.find((g) => g.annee === 2025), ["FCT-2025-000001"]), g26, [])).length === 0);

// ---- Numéros en double entre téléphones (numérotation locale d'avant le compteur du serveur) ----
const dbl = [
  { id: "l1", quand: 2000, pieces: [{ id: "pB", nom: "Facture", numero: "FCT-2026-000005" }] },      // plus récent : perd son numéro
  { id: "l2", quand: 1000, pieces: [{ id: "pA", nom: "Facture", numero: "FCT-2026-000005" }, { id: "pC", nom: "Reçu", numero: "RCU-2026-000001" }] },   // plus ancien : le garde
  { id: "l3", quand: 3000, pieces: [{ id: "pD", nom: "Facture", numero: "FCT-2026-000006" }] },
];
const r1 = P.retirerNumerosEnDouble(dbl);
ok("un doublon retiré", r1.retirees === 1);
ok("le paiement le plus ancien garde le numéro", r1.lignes[1].pieces[0].numero === "FCT-2026-000005");
ok("le plus récent le perd (sera renuméroté)", r1.lignes[0].pieces[0].numero === undefined && r1.lignes[0].pieces[0].id === "pB");
ok("les numéros uniques sont intacts", r1.lignes[1].pieces[1].numero === "RCU-2026-000001" && r1.lignes[2] === dbl[2]);
ok("la pièce sans numéro rejoint le plan de numérotation", P.planNumerotation(r1.lignes).some((g) => g.prefixe === "FCT" && g.pieces.length === 1));
ok("sans doublon : rien ne change", P.retirerNumerosEnDouble(r1.lignes).retirees === 0 && P.retirerNumerosEnDouble(r1.lignes).lignes === r1.lignes);
const m1 = P.retirerNumerosEnDouble([dbl[0], dbl[1]]).lignes, m2 = P.retirerNumerosEnDouble([dbl[1], dbl[0]]).lignes;
ok("résultat identique quel que soit l'ordre des lignes (deux téléphones convergent)", m1.find((l) => l.id === "l1").pieces[0].numero === undefined && m2.find((l) => l.id === "l1").pieces[0].numero === undefined);
ok("même pièce présente deux fois : pas un doublon", P.retirerNumerosEnDouble([dbl[1], { ...dbl[1] }]).retirees === 0);

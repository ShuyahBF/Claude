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
  { id: 1, date: 1, montant: 7000, motif: "Consommables SAWALI", tiers: "tamara", pieces: [{ id: "p1", numero: "FCT-2026-000001", nom: "Facture" }] },
  { id: 2, date: 2, montant: 1500, motif: "", tiers: "CAFE PYRAMIDE", pieces: [{ id: "p2", numero: "RCU-2026-000002", nom: "Reçu" }] },
  { id: 3, date: 3, montant: 500, pieces: [] },
];
ok("recherche par numéro", P.piecesCorrespondant(lignes, "fct-2026").length === 1);
ok("recherche par préfixe", P.piecesCorrespondant(lignes, "RCU")[0].piece.id === "p2");
ok("recherche par motif sans accent", P.piecesCorrespondant(lignes, "consommables sawali").length === 1);
ok("recherche vide", P.piecesCorrespondant(lignes, "  ").length === 0);
ok("aucun résultat", P.piecesCorrespondant(lignes, "ZZZ").length === 0);

// Test du solde biffé avant le partage de SMS (partie pure du site ; le même cas est testé côté serveur). Données FICTIVES.
const ok = (n, v) => { console.log((v ? "OK  " : "ECHEC ") + n); if (!v) process.exitCode = 1; };
const P = await import("../src/lib/biffer.js");
ok("solde biffé, montant du paiement gardé", P.biffer("Paiement de 15 000 FCFA reussi. Votre solde est de 432 603 FCFA. Id: OM1") === "Paiement de 15 000 FCFA reussi. Votre solde est de ••••. Id: OM1");
ok("nouveau solde", P.biffer("Nouveau solde: 5030 FCFA") === "Nouveau solde: ••••");
ok("plusieurs soldes", P.biffer("Ancien solde 1000 FCFA, nouveau solde 500 FCFA") === "Ancien solde ••••, nouveau solde ••••");
ok("sans solde : inchangé", P.biffer("Vous avez paye 2500 FCFA") === "Vous avez paye 2500 FCFA");
ok("répétable sans effet", P.biffer(P.biffer("solde 12,500.00 F CFA")) === "solde ••••");
ok("aucun chiffre du solde ne reste", !/432/.test(P.biffer("Solde actuel : 432 603 FCFA")));

// Test du découpage d'un partage de SMS en envois de 8 SMS au plus (web 184). Logique pure, données fictives.
const ok = (n, v) => { console.log((v ? "OK  " : "ECHEC ") + n); if (!v) process.exitCode = 1; };
const L = await import("../src/lib/lotsPartage.js");

const dixHuit = Array.from({ length: 18 }, (_, i) => i + 1);
const lots = L.decouperEnLots(dixHuit);
ok("18 SMS → 3 partages", lots.length === 3);
ok("8 + 8 + 2, dans l'ordre", lots[0].length === 8 && lots[1].length === 8 && lots[2].length === 2 && lots[2][1] === 18);
ok("aucun SMS perdu ni doublé", lots.flat().join(",") === dixHuit.join(","));
ok("8 SMS → 1 seul partage", L.decouperEnLots(dixHuit.slice(0, 8)).length === 1);
ok("aucun SMS → aucun partage", L.decouperEnLots([]).length === 0 && L.nombrePartages(0) === 0);
ok("taille invalide : repli sans boucle infinie", L.decouperEnLots([1, 2, 3], 0).length === 1);
ok("limite identique au serveur (8)", L.SMS_PAR_PARTAGE === 8);
ok("libellé : 18 SMS en 3 partages", L.libelleEnvoi(18, 18) === "📤 Envoyer 18 SMS en 3 partages (dont 18 en image)");
ok("libellé : un seul partage, inchangé", L.libelleEnvoi(3, 0) === "📤 Envoyer 3 SMS");

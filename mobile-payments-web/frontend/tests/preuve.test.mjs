// Version 188 — codes de vérification des preuves (partie pure). Mêmes règles que le serveur : 12 caractères, alphabet sans 0/O/1/I/L.
const ok = (n, v) => { console.log((v ? "OK  " : "ECHEC ") + n); if (!v) process.exitCode = 1; };
const P = await import("../src/lib/preuve.js");
const RE = /^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{12}$/;   // copie de RE_VERIF côté serveur
const codes = Array.from({ length: 2000 }, () => P.codeVerification());
ok("12 caractères de l'alphabet autorisé", codes.every((c) => RE.test(c)));
ok("jamais deux fois le même sur 2 000 tirages", new Set(codes).size === codes.length);
ok("lisible par groupes de 4", P.codeLisible("K7QMX2RHP9TA") === "K7QM-X2RH-P9TA");
ok("code vide : rien", P.codeLisible("") === "");

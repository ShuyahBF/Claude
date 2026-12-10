// La version du site et celle de la passerelle doivent être IDENTIQUES : sinon le bandeau « nouvelle version » s'afficherait en permanence.
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { VERSION } from "../src/version.js";

const passerelle = readFileSync(new URL("../../passerelle/version.py", import.meta.url), "utf8").match(/VERSION = "([^"]+)"/)[1];
const paquet = JSON.parse(readFileSync(new URL("../package.json", import.meta.url), "utf8")).version;
assert.equal(VERSION, passerelle, "src/version.js et passerelle/version.py diffèrent");
assert.equal(VERSION, paquet, "src/version.js et package.json diffèrent");
console.log(`version : OK (${VERSION})`);

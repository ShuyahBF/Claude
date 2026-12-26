// ===== Protection du mot de passe / PIN : seule une empreinte salée (PBKDF2) est gardée =====
export const LONGUEUR_MIN = 4
const base64 = (octets) => btoa(String.fromCharCode(...new Uint8Array(octets)))
export const nouveauSel = () => base64(crypto.getRandomValues(new Uint8Array(16)))

export async function empreinte(motDePasse, sel) {
  const cle = await crypto.subtle.importKey('raw', new TextEncoder().encode(motDePasse), 'PBKDF2', false, ['deriveBits'])
  const bits = await crypto.subtle.deriveBits(
    { name: 'PBKDF2', hash: 'SHA-256', iterations: 210000, salt: Uint8Array.from(atob(sel), (c) => c.charCodeAt(0)) }, cle, 256)
  return base64(bits)
}

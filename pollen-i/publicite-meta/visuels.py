# Visuels de la publicité Meta de Pollen-i : une page HTML par visuel, photographiée à la taille exacte demandée par Meta.
import pathlib, sys
from playwright.sync_api import sync_playwright
ICI = pathlib.Path(__file__).parent
CSS = """
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:Inter,Arial,sans-serif;background:#0A1E3D;color:#fff;overflow:hidden}
.fond{position:absolute;inset:0;background:radial-gradient(circle at 85% 8%,#1B3A6B 0,#0A1E3D 55%)}
.alv{position:absolute;right:-90px;top:-70px;width:520px;height:520px;opacity:.16;background:
 radial-gradient(circle,#E9A100 0 46px,transparent 47px) 0 0/150px 130px,radial-gradient(circle,#E9A100 0 46px,transparent 47px) 75px 65px/150px 130px}
.c{position:absolute;inset:0;padding:70px;display:flex;flex-direction:column}
.marque{display:flex;align-items:center;gap:18px;font-weight:800;font-size:46px}
.marque .a{font-size:60px}
.sur{color:#FFD56B;font-weight:700;font-size:34px;letter-spacing:.04em;text-transform:uppercase;margin-top:44px}
h1{font-size:92px;line-height:1.04;font-weight:800;margin-top:14px;letter-spacing:-.02em}
h1 em{font-style:normal;color:#E9A100}
p.s{font-size:38px;line-height:1.3;color:#DCE6F5;margin-top:22px}
.g{display:grid;grid-template-columns:1fr 1fr;gap:18px;margin-top:38px}
.p{background:#ffffff14;border:2px solid #ffffff26;border-radius:26px;padding:20px 22px;font-size:31px;font-weight:600;display:flex;align-items:center;gap:14px;line-height:1.15}
.p i{font-style:normal;font-size:42px}
.bas{margin-top:auto;display:flex;align-items:center;justify-content:space-between;gap:20px}
.cta{background:#E9A100;color:#0A1E3D;font-weight:800;font-size:40px;border-radius:999px;padding:24px 44px}
.petit{font-size:27px;color:#B9C7DD;line-height:1.3;text-align:right}
.tv{margin-top:36px;border:14px solid #000;border-radius:22px;box-shadow:0 30px 60px #0008;overflow:hidden;background:#000}
.tv img{display:block;width:100%}
.pied{width:240px;height:16px;background:#000;border-radius:0 0 12px 12px;margin:0 auto}
.num{position:absolute;right:70px;top:70px;font-size:30px;color:#FFD56B;font-weight:700}
.gros{font-size:210px;line-height:1;margin-top:40px}
"""
def page(l, h, corps): return '<!DOCTYPE html><html lang="fr"><meta charset="utf-8"><style>%s body{width:%dpx;height:%dpx}</style><body><div class="fond"></div><div class="alv"></div>%s</body></html>' % (CSS, l, h, corps)
MARQUE = '<div class="marque"><span class="a">🐝</span>Pollen-i</div>'
def pastilles(liste): return '<div class="g">' + ''.join('<div class="p"><i>%s</i>%s</div>' % x for x in liste) + '</div>'
BAS = '<div class="bas"><div class="cta">⬇ Télécharger</div><div class="petit">Android · Essai gratuit 10 jours<br>shuyahstore.store</div></div>'
ATOUTS = [('🐝', 'Coach IA Liluvine'), ('📷', 'Cours photographiés et lus'), ('📅', 'Planning calculé pour toi'), ('🎓', 'Évaluations notées sur 10'),
          ('📺', 'Révisions sur la télé'), ('👨‍👩‍👧', 'Suivi par un parent')]
visuels = {
 'pollen-i-pub-carre-1080x1080': (1080, 1080, '<div class="c">' + MARQUE + '<div class="sur">Du primaire à l\'université</div><h1>Tes révisions,<br><em>organisées par l\'IA.</em></h1>' + pastilles(ATOUTS) + BAS + '</div>'),
 'pollen-i-pub-portrait-1080x1350': (1080, 1350, '<div class="c">' + MARQUE + '<div class="sur">Du primaire à l\'université</div><h1>Tes révisions,<br><em>organisées par l\'IA.</em></h1><p class="s">Photographie ton cahier. Liluvine, ta coach, prépare ton planning, t\'interroge sur TES cours et suit tes progrès.</p>' + pastilles(ATOUTS + [('🖍️', 'Schémas et explications'), ('👥', 'Classes et groupes d\'étude')]) + BAS + '</div>'),
 'pollen-i-pub-story-1080x1920': (1080, 1920, '<div class="c" style="padding:150px 70px 190px">' + MARQUE + '<div class="sur">Du primaire à l\'université</div><h1 style="font-size:104px">Tes révisions,<br><em>organisées par l\'IA.</em></h1><p class="s">Photographie ton cahier. Liluvine, ta coach, prépare ton planning, t\'interroge sur TES cours et suit tes progrès.</p><div class="tv"><img src="tele.png"></div><div class="pied"></div>' + pastilles(ATOUTS[:4]) + BAS + '</div>'),
}
CARTES = [
 ('🐝', 'Liluvine, ta coach IA', 'Elle te prévient avant chaque séance, t\'interroge et t\'explique à ton niveau.'),
 ('📷', 'Ton cahier dans ton téléphone', 'Photographie tes cours : le texte est lu, classé par matière et chapitre, lisible sans Internet.'),
 ('📅', 'Un planning calculé pour toi', 'Selon tes coefficients, tes heures libres et tes points faibles. Sur ton téléphone, sans Internet.'),
 ('🎓', 'Évalué sur TES cours', 'Questions automatiques, note sur 10, correction, et ta progression essai après essai.'),
 ('📺', 'Révise sur la télé du salon', 'Ta télé devient le miroir de ton téléphone : cours, planning et corrections en grand.'),
 ('🖍️', 'Schémas et explications', 'Un passage difficile ? Demande à Liluvine, à ton groupe d\'étude ou à tes parents. Les cours s\'illustrent.'),
 ('👨‍👩‍👧', 'Parents et tuteurs rassurés', 'L\'élève partage son travail ; le parent suit les notes et peut aider. Gratuit pour le parent.'),
 ('👥', 'Classes et groupes d\'étude', 'Un professeur ou des camarades : mêmes cours, mêmes évaluations, progression de chacun.'),
 ('📔', 'Un journal intime, vraiment privé', 'Chiffré, gardé sur ton téléphone, jamais envoyé. Et un mode Concentration contre les distractions.'),
]
for i, (e, t, d) in enumerate(CARTES, 1):
    visuels['pollen-i-carrousel-%d' % i] = (1080, 1080, '<div class="c">' + MARQUE + '<div class="num">%d / %d</div><div class="gros">%s</div><h1 style="font-size:80px;margin-top:26px">%s</h1><p class="s" style="font-size:42px">%s</p>%s</div>' % (i, len(CARTES), e, t, d, BAS))
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium')
    for nom, (l, h, corps) in visuels.items():
        (ICI / (nom + '.html')).write_text(page(l, h, corps), encoding='utf-8')
        pg = b.new_page(viewport={'width': l, 'height': h}); pg.goto('file://%s/%s.html' % (ICI, nom)); pg.wait_for_timeout(300)
        deborde = pg.evaluate("[].some.call(document.querySelectorAll('.c > *, .p'), function (e) { var r = e.getBoundingClientRect(); return r.bottom > innerHeight - 40 || r.right > innerWidth - 40 || e.scrollWidth > e.clientWidth + 2; })")
        pg.screenshot(path=str(ICI / (nom + '.png'))); pg.close(); (ICI / (nom + '.html')).unlink()
        print(nom, 'DÉBORDE' if deborde else 'ok')
    b.close()

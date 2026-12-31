// Fichier GÉNÉRÉ par passerelle/exporter_reference.py : ne pas modifier à la main.
export default {
 "protocoles": [
  {
   "code": "rtsp",
   "nom": "RTSP — caméras IP et enregistreurs (le plus courant)",
   "port": 554,
   "champs": [
    "hote",
    "port",
    "chemin",
    "identifiants"
   ],
   "aide": "Protocole de presque toutes les caméras IP. Choisissez le fabricant pour pré-remplir le chemin."
  },
  {
   "code": "onvif",
   "nom": "ONVIF — la caméra indique elle-même son flux",
   "port": 80,
   "champs": [
    "hote",
    "port",
    "identifiants"
   ],
   "aide": "La passerelle interroge la caméra (norme ONVIF) et retrouve seule l'adresse du flux vidéo."
  },
  {
   "code": "rtsps",
   "nom": "RTSPS — RTSP chiffré",
   "port": 322,
   "champs": [
    "hote",
    "port",
    "chemin",
    "identifiants"
   ],
   "aide": "Comme RTSP, mais chiffré (caméras récentes)."
  },
  {
   "code": "mjpeg",
   "nom": "HTTP MJPEG — suite d'images par le web",
   "port": 80,
   "champs": [
    "hote",
    "port",
    "chemin",
    "identifiants",
    "securise"
   ],
   "aide": "Anciennes caméras et webcams réseau : la vidéo est une suite d'images JPEG."
  },
  {
   "code": "instantane",
   "nom": "HTTP image fixe — photo JPEG relue en boucle",
   "port": 80,
   "champs": [
    "hote",
    "port",
    "chemin",
    "identifiants",
    "securise"
   ],
   "aide": "La caméra ne donne qu'une photo : la passerelle la relit deux fois par seconde."
  },
  {
   "code": "hls",
   "nom": "HLS — flux web (.m3u8)",
   "port": 443,
   "champs": [
    "hote",
    "port",
    "chemin",
    "identifiants",
    "securise"
   ],
   "aide": "Flux diffusé par un serveur vidéo ou un service en ligne (adresse en .m3u8)."
  },
  {
   "code": "rtmp",
   "nom": "RTMP — flux poussé vers un serveur",
   "port": 1935,
   "champs": [
    "hote",
    "port",
    "chemin",
    "identifiants"
   ],
   "aide": "Flux relayé par un serveur RTMP (encodeurs, caméras de diffusion)."
  },
  {
   "code": "usb",
   "nom": "Webcam / caméra USB branchée sur la passerelle",
   "port": null,
   "champs": [
    "numero"
   ],
   "aide": "Caméra branchée sur le PC de la passerelle : 0 = première caméra, 1 = deuxième…"
  },
  {
   "code": "telephone",
   "nom": "Téléphone — utiliser un téléphone comme caméra",
   "port": null,
   "champs": [],
   "aide": "Le téléphone filme avec l'application Vigie (mode caméra) et envoie les images à la passerelle. Un code de liaison est fourni après l'enregistrement."
  },
  {
   "code": "tuya",
   "nom": "Tuya / Smart Life — caméras Wi-Fi vendues avec l'application Smart Life ou Tuya Smart",
   "port": null,
   "champs": [
    "tuya"
   ],
   "aide": "Ces caméras n'ont pas de flux local : la passerelle demande le flux au service officiel de Tuya (par Internet). Il faut un projet gratuit sur la plateforme développeur Tuya, relié à votre compte Smart Life."
  },
  {
   "code": "fichier",
   "nom": "Fichier vidéo (essai sans caméra)",
   "port": null,
   "champs": [
    "fichier"
   ],
   "aide": "Vidéo déposée dans le dossier « videos » des données de la passerelle : pratique pour essayer les détections."
  },
  {
   "code": "url",
   "nom": "Adresse complète (autre protocole : SRT, UDP, RTP…)",
   "port": null,
   "champs": [
    "url",
    "identifiants"
   ],
   "aide": "Collez l'adresse complète du flux telle que la donne le fabricant."
  }
 ],
 "fabricants": [
  {
   "nom": "Hikvision",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "Dahua",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1",
   "pilotage": "dahua"
  },
  {
   "nom": "Amcrest",
   "region": "Amériques",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1",
   "pilotage": "dahua"
  },
  {
   "nom": "Imou",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1",
   "pilotage": "onvif"
  },
  {
   "nom": "Axis",
   "region": "Europe",
   "port": 554,
   "principal": "/axis-media/media.amp",
   "secondaire": "/axis-media/media.amp?resolution=640x360",
   "pilotage": "axis"
  },
  {
   "nom": "Reolink",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/h264Preview_01_main",
   "secondaire": "/h264Preview_01_sub",
   "pilotage": "onvif"
  },
  {
   "nom": "TP-Link Tapo",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/stream1",
   "secondaire": "/stream2",
   "pilotage": "onvif"
  },
  {
   "nom": "TP-Link VIGI",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/stream1",
   "secondaire": "/stream2",
   "pilotage": "onvif"
  },
  {
   "nom": "Foscam",
   "region": "Asie-Pacifique",
   "port": 88,
   "principal": "/videoMain",
   "secondaire": "/videoSub",
   "pilotage": "foscam"
  },
  {
   "nom": "Uniview",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/media/video1",
   "secondaire": "/media/video2",
   "pilotage": "onvif"
  },
  {
   "nom": "Ezviz",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/h264/ch1/main/av_stream",
   "secondaire": "/h264/ch1/sub/av_stream",
   "pilotage": "onvif"
  },
  {
   "nom": "Hanwha (Samsung Wisenet)",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/profile1/media.smp",
   "secondaire": "/profile2/media.smp",
   "pilotage": "onvif"
  },
  {
   "nom": "Bosch",
   "region": "Europe",
   "port": 554,
   "principal": "/rtsp_tunnel",
   "secondaire": "/rtsp_tunnel?inst=2",
   "pilotage": "onvif"
  },
  {
   "nom": "Vivotek",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/live.sdp",
   "secondaire": "/live2.sdp",
   "pilotage": "onvif"
  },
  {
   "nom": "D-Link",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/live1.sdp",
   "secondaire": "/live2.sdp",
   "pilotage": "onvif"
  },
  {
   "nom": "Mobotix",
   "region": "Europe",
   "port": 554,
   "principal": "/mobotix.h264",
   "secondaire": "/mobotix.mjpeg",
   "pilotage": ""
  },
  {
   "nom": "Arecont Vision",
   "region": "Amériques",
   "port": 554,
   "principal": "/h264.sdp",
   "secondaire": "/h264.sdp?res=half",
   "pilotage": ""
  },
  {
   "nom": "Avigilon",
   "region": "Amériques",
   "port": 554,
   "principal": "/defaultPrimary?streamType=u",
   "secondaire": "/defaultSecondary?streamType=u",
   "pilotage": "onvif"
  },
  {
   "nom": "Digital Watchdog",
   "region": "Amériques",
   "port": 554,
   "principal": "/h264",
   "secondaire": "/h264",
   "pilotage": ""
  },
  {
   "nom": "Epcom",
   "region": "Amériques",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "Grandstream",
   "region": "Amériques",
   "port": 554,
   "principal": "/0",
   "secondaire": "/4",
   "pilotage": ""
  },
  {
   "nom": "IC Realtime",
   "region": "Amériques",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1",
   "pilotage": "dahua"
  },
  {
   "nom": "Intelbras",
   "region": "Amériques",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1",
   "pilotage": "dahua"
  },
  {
   "nom": "Lorex",
   "region": "Amériques",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1",
   "pilotage": "dahua"
  },
  {
   "nom": "LTS",
   "region": "Amériques",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "Pelco",
   "region": "Amériques",
   "port": 554,
   "principal": "/stream1",
   "secondaire": "/stream2",
   "pilotage": "onvif"
  },
  {
   "nom": "TRENDnet",
   "region": "Amériques",
   "port": 554,
   "principal": "/play1.sdp",
   "secondaire": "/play2.sdp",
   "pilotage": "onvif"
  },
  {
   "nom": "Wyze (micrologiciel RTSP)",
   "region": "Amériques",
   "port": 554,
   "principal": "/live",
   "secondaire": "/live",
   "pilotage": ""
  },
  {
   "nom": "ABUS",
   "region": "Europe",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "Dallmeier",
   "region": "Europe",
   "port": 554,
   "principal": "/encoder1",
   "secondaire": "/encoder2",
   "pilotage": "onvif"
  },
  {
   "nom": "INSTAR",
   "region": "Europe",
   "port": 554,
   "principal": "/11",
   "secondaire": "/12",
   "pilotage": "onvif"
  },
  {
   "nom": "Safire",
   "region": "Europe",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "Annke",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "AVTech",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/live/h264",
   "secondaire": "/live/mpeg4",
   "pilotage": "onvif"
  },
  {
   "nom": "CP Plus",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1",
   "pilotage": "dahua"
  },
  {
   "nom": "Ctronics",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/11",
   "secondaire": "/12",
   "pilotage": "onvif"
  },
  {
   "nom": "Edimax",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/ipcam_h264.sdp",
   "secondaire": "/ipcam.sdp",
   "pilotage": ""
  },
  {
   "nom": "Eufy",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/live0",
   "secondaire": "/live1",
   "pilotage": ""
  },
  {
   "nom": "GeoVision",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/CH001.sdp",
   "secondaire": "/CH002.sdp",
   "pilotage": "onvif"
  },
  {
   "nom": "HiLook",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "HiWatch",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "Huawei",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/LiveMedia/ch1/Media1",
   "secondaire": "/LiveMedia/ch1/Media2",
   "pilotage": "onvif"
  },
  {
   "nom": "iCSee / XMEye (Xiongmai)",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/user={utilisateur}_password={mot_de_passe}_channel=1_stream=0.sdp?real_stream",
   "secondaire": "/user={utilisateur}_password={mot_de_passe}_channel=1_stream=1.sdp?real_stream",
   "pilotage": "onvif"
  },
  {
   "nom": "ieGeek",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/11",
   "secondaire": "/12",
   "pilotage": "onvif"
  },
  {
   "nom": "Jennov",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/11",
   "secondaire": "/12",
   "pilotage": "onvif"
  },
  {
   "nom": "Mercusys",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/stream1",
   "secondaire": "/stream2",
   "pilotage": "onvif"
  },
  {
   "nom": "Milesight",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/main",
   "secondaire": "/sub",
   "pilotage": "onvif"
  },
  {
   "nom": "Panasonic / i-PRO",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/MediaInput/h264/stream_1",
   "secondaire": "/MediaInput/h264/stream_2",
   "pilotage": "onvif"
  },
  {
   "nom": "Prama",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102",
   "pilotage": "hikvision"
  },
  {
   "nom": "Sonoff",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/av_stream/ch0",
   "secondaire": "/av_stream/ch1",
   "pilotage": "onvif"
  },
  {
   "nom": "Sony",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/media/video1",
   "secondaire": "/media/video2",
   "pilotage": "onvif"
  },
  {
   "nom": "Sricam",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/onvif1",
   "secondaire": "/onvif2",
   "pilotage": "onvif"
  },
  {
   "nom": "Swann",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/ch01/0",
   "secondaire": "/ch01/1",
   "pilotage": "onvif"
  },
  {
   "nom": "Tiandy",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/1/1",
   "secondaire": "/1/2",
   "pilotage": "onvif"
  },
  {
   "nom": "TVT",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/profile1",
   "secondaire": "/profile2",
   "pilotage": "onvif"
  },
  {
   "nom": "V380",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/live/ch00_0",
   "secondaire": "/live/ch00_1",
   "pilotage": "onvif"
  },
  {
   "nom": "Wansview",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/live/ch0",
   "secondaire": "/live/ch1",
   "pilotage": "onvif"
  },
  {
   "nom": "Yi (micrologiciel yi-hack)",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/ch0_0.h264",
   "secondaire": "/ch0_1.h264",
   "pilotage": ""
  },
  {
   "nom": "Yoosee",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/onvif1",
   "secondaire": "/onvif2",
   "pilotage": "onvif"
  },
  {
   "nom": "Zmodo",
   "region": "Asie-Pacifique",
   "port": 554,
   "principal": "/tcp/av0_0",
   "secondaire": "/tcp/av0_1",
   "pilotage": ""
  }
 ],
 "conseils": [
  {
   "mots": [
    "tuya",
    "smart life",
    "smartlife"
   ],
   "acces": "api",
   "texte": "Caméra Tuya / Smart Life : choisissez le protocole « Tuya / Smart Life » ; Vigie demande le flux au service officiel de Tuya (compte développeur gratuit nécessaire)."
  },
  {
   "mots": [
    "nest",
    "google"
   ],
   "acces": "api",
   "texte": "Google Nest : le flux passe par l'interface officielle de Google (« Device Access », accord Google du propriétaire). Vigie ne la prend pas encore en charge."
  },
  {
   "mots": [
    "ring"
   ],
   "acces": "partenaires",
   "texte": "Ring : l'interface officielle d'Amazon est réservée aux partenaires agréés ; aucun flux local. Non lisible par Vigie."
  },
  {
   "mots": [
    "arlo"
   ],
   "acces": "partenaires",
   "texte": "Arlo : interface réservée aux partenaires du fabricant, flux chiffré ; aucun flux local. Non lisible par Vigie."
  },
  {
   "mots": [
    "blink"
   ],
   "acces": "aucun",
   "texte": "Blink : aucun accès local ni interface officielle connus. Non lisible par Vigie."
  },
  {
   "mots": [
    "verkada"
   ],
   "acces": "reglage",
   "texte": "Verkada : activez le flux RTSP local de la caméra dans Verkada Command, puis collez son adresse avec le protocole « Adresse complète »."
  },
  {
   "mots": [
    "unifi",
    "ubiquiti"
   ],
   "acces": "reglage",
   "texte": "Ubiquiti UniFi : activez RTSP sur la caméra dans UniFi Protect, puis collez l'adresse donnée (port 7447) avec le protocole « Adresse complète »."
  },
  {
   "mots": [
    "xiaomi",
    "mi home",
    "imilab"
   ],
   "acces": "aucun",
   "texte": "Xiaomi / Imilab : pas de flux standard ni d'interface officielle, la caméra passe par le nuage Xiaomi. Cherchez dans Mi Home une option « RTSP » (rares modèles) ; sinon un relais go2rtc est nécessaire."
  },
  {
   "mots": [
    "ezviz"
   ],
   "acces": "reglage",
   "texte": "Ezviz : activez d'abord RTSP dans l'application Ezviz (Réglages → Serveur local) ; le mot de passe est le code de vérification collé sous la caméra."
  },
  {
   "mots": [
    "tapo"
   ],
   "acces": "reglage",
   "texte": "TP-Link Tapo : créez d'abord le « compte de la caméra » dans l'application Tapo (Réglages avancés) ; ce sont ces identifiants qu'il faut saisir ici."
  },
  {
   "mots": [
    "wyze"
   ],
   "acces": "reglage",
   "texte": "Wyze : le flux RTSP demande le micrologiciel RTSP proposé par Wyze pour certains modèles."
  },
  {
   "mots": [
    "eufy"
   ],
   "acces": "reglage",
   "texte": "Eufy : activez « RTSP / NAS » dans l'application Eufy (certains modèles seulement, parfois limité aux événements)."
  },
  {
   "mots": [
    "ip webcam",
    "droidcam"
   ],
   "acces": "reglage",
   "texte": "Téléphone avec IP Webcam ou DroidCam : protocole « HTTP MJPEG », port 8080 (IP Webcam) ou 4747 (DroidCam), chemin « /video »."
  }
 ],
 "pilotages": [
  {
   "code": "",
   "nom": "Aucun (caméra fixe)",
   "port": null,
   "aide": "La caméra ne bouge pas, ou vous ne souhaitez pas la piloter depuis Vigie."
  },
  {
   "code": "onvif",
   "nom": "ONVIF — la norme (la plupart des caméras motorisées)",
   "port": null,
   "aide": "À essayer en premier. Port laissé vide : Vigie le cherche seule (80, 2020, 8000, 8899…). ONVIF doit être activé dans la caméra."
  },
  {
   "code": "hikvision",
   "nom": "Hikvision ISAPI (Hikvision, HiLook, Annke, LTS, Safire, ABUS…)",
   "port": 80,
   "aide": "Interface propre à Hikvision et aux marques qui revendent son matériel. Port de la page web de la caméra."
  },
  {
   "code": "dahua",
   "nom": "Dahua CGI (Dahua, Amcrest, Lorex, CP Plus, Intelbras…)",
   "port": 80,
   "aide": "Interface propre à Dahua et aux marques qui revendent son matériel. Port de la page web de la caméra."
  },
  {
   "code": "axis",
   "nom": "Axis VAPIX",
   "port": 80,
   "aide": "Interface propre aux caméras Axis. Port de la page web de la caméra."
  },
  {
   "code": "foscam",
   "nom": "Foscam CGI",
   "port": 88,
   "aide": "Interface propre aux caméras Foscam (port 88 en général)."
  }
 ],
 "centres_tuya": [
  {
   "hote": "openapi.tuyaeu.com",
   "nom": "Europe centrale (Afrique, Europe)"
  },
  {
   "hote": "openapi-weaz.tuyaeu.com",
   "nom": "Europe de l'Ouest"
  },
  {
   "hote": "openapi.tuyaus.com",
   "nom": "Amérique de l'Ouest"
  },
  {
   "hote": "openapi-ueaz.tuyaus.com",
   "nom": "Amérique de l'Est"
  },
  {
   "hote": "openapi.tuyain.com",
   "nom": "Inde"
  },
  {
   "hote": "openapi.tuyacn.com",
   "nom": "Chine"
  },
  {
   "hote": "openapi-sg.iotbing.com",
   "nom": "Singapour"
  }
 ],
 "detecteurs": {
  "visages": {
   "disponible": true,
   "message": ""
  },
  "plaques": {
   "disponible": true,
   "message": ""
  }
 }
};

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
   "port": 554,
   "principal": "/Streaming/Channels/101",
   "secondaire": "/Streaming/Channels/102"
  },
  {
   "nom": "Dahua",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1"
  },
  {
   "nom": "Amcrest",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1"
  },
  {
   "nom": "Imou",
   "port": 554,
   "principal": "/cam/realmonitor?channel=1&subtype=0",
   "secondaire": "/cam/realmonitor?channel=1&subtype=1"
  },
  {
   "nom": "Axis",
   "port": 554,
   "principal": "/axis-media/media.amp",
   "secondaire": "/axis-media/media.amp?resolution=640x360"
  },
  {
   "nom": "Reolink",
   "port": 554,
   "principal": "/h264Preview_01_main",
   "secondaire": "/h264Preview_01_sub"
  },
  {
   "nom": "TP-Link Tapo",
   "port": 554,
   "principal": "/stream1",
   "secondaire": "/stream2"
  },
  {
   "nom": "TP-Link VIGI",
   "port": 554,
   "principal": "/stream1",
   "secondaire": "/stream2"
  },
  {
   "nom": "Foscam",
   "port": 88,
   "principal": "/videoMain",
   "secondaire": "/videoSub"
  },
  {
   "nom": "Uniview",
   "port": 554,
   "principal": "/media/video1",
   "secondaire": "/media/video2"
  },
  {
   "nom": "Ezviz",
   "port": 554,
   "principal": "/h264/ch1/main/av_stream",
   "secondaire": "/h264/ch1/sub/av_stream"
  },
  {
   "nom": "Hanwha (Samsung Wisenet)",
   "port": 554,
   "principal": "/profile1/media.smp",
   "secondaire": "/profile2/media.smp"
  },
  {
   "nom": "Bosch",
   "port": 554,
   "principal": "/rtsp_tunnel",
   "secondaire": "/rtsp_tunnel?inst=2"
  },
  {
   "nom": "Vivotek",
   "port": 554,
   "principal": "/live.sdp",
   "secondaire": "/live2.sdp"
  },
  {
   "nom": "D-Link",
   "port": 554,
   "principal": "/live1.sdp",
   "secondaire": "/live2.sdp"
  },
  {
   "nom": "Mobotix",
   "port": 554,
   "principal": "/mobotix.h264",
   "secondaire": "/mobotix.mjpeg"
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

LECTEUR VIDEO - application Android (version 1 : vidéos du téléphone)

POUR FABRIQUER L'APK
1. Installe Android Studio sur ton PC (gratuit, developer.android.com/studio).
2. Décompresse ce dossier, puis Android Studio > File > Open > choisis le dossier LecteurVideo.
3. Attends la fin de "Gradle sync" (il télécharge tout seul ce qu'il faut ; accepte les mises à jour proposées).
4. Menu Build > Build App Bundle(s) / APK(s) > Build APK(s).
5. Android Studio affiche "locate" : le fichier est app/build/outputs/apk/debug/app-debug.apk.
6. Copie-le sur ton S23, ouvre-le, autorise "Installer des applis inconnues" si le téléphone le demande.

FONCTIONS
- Ajouter des vidéos ou un dossier entier (parcouru avec ses sous-dossiers).
- Regroupement automatique : nom.partie01sur03.mp4, "part2", "cd1", ".001"... lus d'une traite,
  une seule barre de progression pour toute la vidéo.
- Séries reconnues (S02E03, 2x03, Saison 2 épisode 3, Episode 4) : repliables, triées, épisode suivant automatique.
- Reprise à la dernière position, marque "vu".
- Plein écran, double tap = -10 s / +10 s, formats d'image (ajusté / étiré / recadré), vitesse, image dans l'image (PiP).

PAS ENCORE DANS CETTE VERSION
- Telegram (lecture en flux) et archives zip chiffrées : étape suivante.
- Regroupement par "début de nom" (10 premiers caractères).

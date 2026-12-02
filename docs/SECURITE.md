# Sécurité et confidentialité — audit v0.1.3, révisé en v0.1.4

Audit fait avant la publication du dépôt (décembre 2026) : dépôt, application, APK.

## 1. Dépôt

| Contrôle | Résultat |
|---|---|
| Secrets dans les fichiers et l'historique Git (jetons, clés, mots de passe) | Aucun |
| Fichiers sensibles (keystore, `local.properties`, `.env`) | Aucun ; exclus par `.gitignore` |
| Données personnelles (noms, adresses, contenus de messages) | Aucune. Les tests utilisent des noms fictifs, les captures sont générées. |
| Auteur des commits | Adresse GitHub anonyme (`users.noreply.github.com`) |

## 2. Application

### Mesures en place

- **Aucune permission réseau** : `INTERNET` est retirée même si une bibliothèque l'ajoutait. Vérifié sur l'APK.
- **Pas de sauvegarde cloud ni de transfert d'appareil** : `allowBackup=false`, règles d'extraction vides.
- **Contenu des messages en mémoire vive uniquement** : jamais écrit sur le disque, jamais journalisé (aucun `Log`).
- **Composants exportés** :
  - `MainActivity` : point d'entrée du lanceur. Un Intent externe ne peut ouvrir que la fiche d'une app **installée**, au nom de paquet valide.
  - `ArsenicListenerService` : protégé par `BIND_NOTIFICATION_LISTENER_SERVICE`, seul le système peut s'y lier.
  - `ProfileInstallReceiver` (AndroidX) : protégé par `DUMP`.
- **Cloisonnement des profils** : les notifications d'un autre profil (professionnel, autre utilisateur) ne sont **jamais** lues ni recopiées. Testé.
- **Écran de verrouillage** : une copie n'est jamais plus visible que l'original déclaré par son app. La version publique masque le contenu. Les réglages système globaux s'appliquent toujours.
- **Raccourcis de conversation** (nom et photo du contact) : supprimés dès que la copie disparaît, et purgés au redémarrage du service. Testé.
  - ⚠️ Ils **ne peuvent pas** être masqués du lanceur. D'après le SDK, un raccourci exclu de `SURFACE_LAUNCHER` n'est pas publié du tout : la copie perdrait son statut de conversation. Ce « durcissement » de la v0.1.3 a été retiré en v0.1.4 après le test sur l'appareil. Un test empêche désormais de le réintroduire.
- **Import SVG** : entités XML désactivées (protection contre les « bombes » d'expansion), aucun fichier externe chargé, 4 Mo maximum. Les PNG/JPEG sont décodés à taille réduite.
- **URI d'autres apps** : jamais republiées. Les icônes sont rechargées en bitmap ou écartées.
- **Anti-boucle et anti-doublon** : Arsenic ignore ses propres notifications et toute notification marquée comme copie.
- **Presse-papiers** : le rapport de diagnostic, sans aucun contenu de message, est marqué « sensible » (Android 13+).

### Risques résiduels (acceptés pour un prototype)

1. **APK de débogage** (`dist/*-debug.apk`) : il est *debuggable*. Une personne ayant un accès ADB à votre téléphone déverrouillé (débogage USB activé) pourrait inspecter la mémoire de l'app. → Pour un usage quotidien, compilez une **version release signée avec votre propre clé** (Android Studio › *Build › Generate Signed App Bundle / APK*) et désactivez le débogage USB quand vous ne l'utilisez pas.
2. **Accès aux notifications** : c'est une permission puissante par nature. Arsenic n'en fait rien d'autre que ce qui est décrit, et le code est public pour le vérifier.
3. **Raccourcis de conversation** : pendant qu'une copie est affichée, le nom et la photo du contact sont conservés par le système, comme pour l'app d'origine. Ils sont aussi visibles dans l'appui long sur l'icône d'Arsenic et, selon le lanceur, dans sa recherche.
4. **Historique des notifications** d'Android, s'il est activé par l'utilisateur : il enregistre aussi les copies.
5. **AndroidSVG 1.4** : bibliothèque stable mais peu mise à jour. Les SVG importés sont choisis par l'utilisateur lui-même.

## 3. Recommandations pour le dépôt public

- Activer **Dependabot alerts** et laisser le **secret scanning** actif (Settings › Code security).
- Choisir une **licence** (MIT, Apache-2.0, GPL-3.0…). Sans licence, le code est visible mais n'est pas réutilisable par d'autres.
- Ne jamais committer de keystore de signature : `*.keystore` est déjà ignoré.

## 4. Signaler un problème

Ouvrez une *issue* GitHub sans y joindre de capture contenant des messages réels, ou contactez le propriétaire du dépôt via GitHub.

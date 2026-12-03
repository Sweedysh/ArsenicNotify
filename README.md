# Arsenic Notify — v0.4.0 (prototype)

Personnalisation **locale et privée** de l'apparence des notifications Android, **sans root**. Le prototype est conçu pour un Nothing Phone sous Nothing OS 5.0 (Android 17), avec une identité noir, blanc et rouge en matrice de points.

<p>
<img src="docs/captures/1_etat.png" width="190" alt="État du service">
<img src="docs/captures/3_labo.png" width="190" alt="Labo">
<img src="docs/captures/5_profil_messenger.png" width="190" alt="Profil Messenger">
<img src="docs/captures/2_apps.png" width="190" alt="Applications">
</p>

> Ces captures sont générées automatiquement sur JVM (Robolectric). Les icônes d'apps y sont vides, car aucune app n'est installée dans cet environnement.

## Pourquoi ce projet

Depuis Android 17, les cartes de notification affichent l'**icône du lanceur** (colorée) de l'app qui publie, au lieu de sa petite icône monochrome, même avec un pack d'icônes monochrome. Arsenic lit les notifications et les **republie** avec une icône monochrome maîtrisée, en conservant les actions d'origine.

L'analyse complète, avec ses sources, se trouve dans **[docs/FAISABILITE.md](docs/FAISABILITE.md)**. En bref :
- modifier une notification d'une autre app est **impossible** sans root ;
- la republier avec notre apparence est **possible** ;
- Android 17 fournit une API publique, `Notification.EXTRA_PREFER_SMALL_ICON`, pour demander la petite icône. Il faut mesurer si Nothing OS la respecte ;
- le **style conversation** (raccourci avec icône personnalisée) est l'autre piste pour l'écran de verrouillage.

## Premiers résultats sur Nothing OS 5.0

Sur le téléphone, avec Instagram, **Nothing OS respecte la petite icône** : la copie s'affiche avec le glyphe monochrome, aussi bien dans le volet (badge de conversation) que sur l'écran verrouillé. Seul l'original reste coloré. Détails dans [docs/FAISABILITE.md § 0](docs/FAISABILITE.md).

**v0.4.0 — sons** :
- **Son par défaut des copies** (écran ÉTAT) et **son propre à chaque app** (profil de l'app), choisis dans le sélecteur de sons du téléphone. Les **sons Nothing** y figurent, ainsi que l'option « Silencieux » (vibration seule).
- Android interdit de modifier le son d'un canal existant : chaque son a donc son propre canal, et l'ancien est supprimé automatiquement.

**v0.3.0 — réglages choisis par l'utilisateur** :
- **Toutes les apps** sont prises en charge d'office, messageries en priorité. Les apps système ne le sont pas.
- **L'original est masqué** et **la copie prend le relais des alertes**, au même niveau que l'original : une notification silencieuse reste silencieuse, une normale sonne, une bannière reste une bannière.
- **Jamais recopiés ni masqués** : appels, alarmes, minuteurs, navigation, musique et médias, notifications plein écran, insistantes ou non effaçables, notifications système.
- **Messageries** : photo de l'expéditeur en grand, logo monochrome de l'app en petit badge. Sans photo, c'est le logo de l'app qui s'affiche. Couleur **gris clair**, style plein.
- **Tuile « Arsenic »** dans les réglages rapides pour mettre en pause ou réactiver. Bouton « Réglages de base pour toutes les apps » dans l'onglet APPS.
- **Version optimisée** : APK release signé (environ 3 Mo), voir [signing/README.md](signing/README.md).
- Licence **MIT**.

**v0.2.0 — remplacement** :
- **Réglages de base** pour les messageries (Instagram, Messenger, WhatsApp, Discord, Telegram, Signal, Snapchat, Messages) : copie automatique en style conversation, **photo de l'expéditeur en grand**, **logo monochrome de l'app en petit badge**, couleur **blanche**.
- Option **« Masquer l'original »** (par app, désactivée par défaut) : la notification de l'app est retirée dès que la copie Arsenic est affichée, résumé de groupe compris. Seule la copie reste. Un original n'est jamais masqué tant que sa copie n'est pas réellement affichée.

**v0.1.4 — correctif** : les copies redeviennent des conversations, avec photo et nom du contact. Le masquage des raccourcis dans le lanceur (v0.1.3) empêchait en réalité Android de les publier ; il est retiré. Pour les groupes, la copie reprend le nom fourni par le système, et le Labo indique si ce nom est disponible.

**v0.1.3 — sécurité** (audit complet dans [docs/SECURITE.md](docs/SECURITE.md)) :
- les notifications du profil professionnel et des autres utilisateurs ne sont jamais recopiées ;
- import SVG durci ;
- l'activité exportée ne peut ouvrir que la fiche d'une app installée ;
- l'outillage d'aperçu Compose (activité exportée inutile) est retiré de l'APK de débogage.

**Nouveautés de la v0.1.2** :
- option **« La copie prend le relais des alertes »** : la copie sonne, vibre et s'affiche en bannière avec le glyphe. Une fois l'original réglé sur « Silencieux » dans les paramètres Android, le logo coloré disparaît des bannières sans que rien ne soit supprimé ;
- chaque nouveau message reçu dans une conversation réalerte, mais pas vos propres réponses.

**Nouveautés de la v0.1.1** :
- les copies de conversations reprennent le **nom et la photo du contact**, comme l'original, et seul le badge d'app devient monochrome. Le réglage « Photo du contact » permet de choisir entre la photo d'origine et le glyphe monochrome ;
- le style conversation est activé par défaut pour les messageries courantes (Instagram, WhatsApp, Telegram, Signal…) ;
- le Labo indique si la photo du contact est disponible dans la notification ;
- tests d'intégration du moteur de copie.

## Ce que fait la v0.1.0

| Demande | Implémentation |
|---|---|
| Autoriser l'accès aux notifications | Onglet **ÉTAT** : ouverture directe du bon interrupteur, aide « paramètres restreints », permission de publication |
| Détecter Messenger et Discord (et Gmail, Messages) | `ArsenicListenerService`. Ces 4 apps sont toujours observées ; les autres, sur activation |
| Notification de test avec icône monochrome | **LABO** : variantes **A** (référence), **B** (`EXTRA_PREFER_SMALL_ICON`), **C** (conversation + raccourci), **D** (grande icône) |
| Comparer avec l'original | **LABO › Notifications réelles détectées** : petite icône d'origine, icône du lanceur et icône Arsenic côte à côte, puis « Publier une copie » (l'original est conservé) |
| Tester l'écran de verrouillage | Délai 10 s / 30 s avant publication, le temps de verrouiller le téléphone |
| Diagnostic local sans contenu | **DIAG** : appareil, état du service, canaux, journal technique en mémoire vive, rapport copiable **sans aucun titre ni texte** |
| Ne pas supprimer les originaux | v0.1.x : garanti. Depuis la v0.2.0 : uniquement sur demande, via l'option « Masquer l'original » de chaque app |

Également inclus (bases des fonctions suivantes) :
- **profils par application** (DataStore) ;
- trois **sources d'icône** : couche monochrome officielle de l'app, glyphe intégré, import **PNG/SVG** converti en monochrome (Auto, Silhouette, zones claires ou sombres, inversion) ;
- style **plein** ou **matrice de points**, couleur d'accent, taille du glyphe, grande icône, avatars monochromes ;
- **copie automatique** par app : désactivée par défaut, gère mises à jour et suppressions, sans doublons ni boucles ;
- **aperçus** des trois rendus possibles.

## Confidentialité et sobriété

- **Aucune permission INTERNET** : vérifié sur l'APK (`aapt2 dump permissions`). Le manifeste retire même `INTERNET` si une bibliothèque tentait de l'ajouter.
- Aucun serveur, aucune télémétrie, aucune publicité, aucune sauvegarde cloud (`allowBackup=false`, règles d'extraction vides).
- Le **contenu des messages n'est jamais écrit sur le disque** : il reste en mémoire vive (`LiveNotificationStore`, 64 entrées max), le temps de recréer la copie. Le journal ne garde qu'une empreinte de clé et des métadonnées de structure.
- Le **nom et la photo du contact** sont confiés au système le temps que la copie est affichée (raccourci de conversation, comme le fait l'app d'origine), puis supprimés.
- Sur le disque, seulement : les préférences d'apparence (DataStore) et les images importées (dossier privé de l'app).
- **Batterie** : aucun minuteur, wakelock ni service de premier plan. Le service réagit aux seuls événements du système, et les apps non concernées sont écartées dès la première instruction. Les icônes sont calculées une fois puis mises en cache.

## Architecture

```
app/src/main/java/com/arsenic/notify/
├── ArsenicApp.kt, AppGraph.kt     Assemblage des composants (injection manuelle)
├── MainActivity.kt
├── core/          Logique pure, testée en JVM
│   ├── AppProfile.kt         profil par app + sérialisation (ProfileCodec)
│   ├── MirrorRegistry.kt     anti-doublons / anti-boucles (identifiants de copies)
│   ├── LockscreenPolicy.kt   visibilité écran verrouillé (jamais plus visible que l'original)
│   └── TargetApps.kt         Messenger, Discord, Gmail, Messages
├── data/          ProfileRepository (DataStore), IconStore (imports PNG/SVG), InstalledApps
├── icons/         MonoMask (Otsu, recadrage, matrice de points — pur Kotlin), Glyphs, IconFactory (cache)
├── notify/        ArsenicListenerService, NotificationProcessor, MirrorEngine (recréation),
│                  ConversationShortcuts, ChannelManager, LabNotifications, NotificationInspector
├── diagnostics/   DiagnosticsLog (mémoire vive), DeviceInfo (rapport)
├── ui/            Compose / Material 3 : thème, police matricielle 5×7, écrans ÉTAT, APPS, LABO, DIAG, profil
└── util/          Intents vers les Paramètres officiels, permissions
```

Flux d'une notification :

```
Messenger ──► NotificationListenerService ──► filtre (app observée ?)
                                              │
                    NotificationInspector (structure seule) ──► Diagnostic (mémoire)
                                              │
                    LiveNotificationStore (mémoire vive)
                                              │  copie auto ou Labo
                    MirrorEngine : skipReason ▸ MirrorRegistry ▸ Builder
                       petite icône = masque monochrome, EXTRA_PREFER_SMALL_ICON,
                       MessagingStyle + raccourci, actions et PendingIntent d'origine,
                       visibilité ≤ original, version publique
                                              │
                    NotificationManager.notify("arsenic.mirror", id)
Original retiré ──► copie retirée          Copie balayée ──► original intact
```

Le découpage par paquets suit des couches indépendantes (`core` sans Android, `data`, `icons`, `notify`, `ui`). Ils peuvent devenir des modules Gradle distincts sans modifier le code. Les textes de l'interface sont en français dans le code. Seuls les libellés visibles par le système (nom de l'app, du service, des canaux) sont dans `strings.xml` ; l'extraction complète est prévue pour l'internationalisation.

## Compilation

Prérequis : **JDK 17** et **Android SDK 36**. Android Studio récent (2025.1.3 « Narwhal 3 » ou plus), ou la ligne de commande.

| Composant | Version |
|---|---|
| Gradle (wrapper) | 8.14.3 |
| AGP | 8.13.2 |
| Kotlin | 2.2.21 |
| Compose BOM | 2025.10.01 |
| DataStore | 1.1.7 |
| AndroidSVG | 1.4 |

```bash
# Android Studio : File › Open › dossier ArsenicNotify, puis Run.
# Ou en ligne de commande :
export ANDROID_HOME=/chemin/vers/Android/Sdk     # ou un fichier local.properties avec sdk.dir=…
./gradlew assembleDebug            # → app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest        # 51 tests : logique pure + moteur de copie, masquage, pause (Robolectric) + interface
                                   #   captures → app/build/outputs/roborazzi/
./gradlew lintDebug                # analyse statique
./gradlew assembleRelease          # APK optimisé (R8), signé si keystore.properties existe (voir signing/README.md)
```

## Installation

| Fichier | Usage |
|---|---|
| `dist/ArsenicNotify-0.4.0.apk` | **Version optimisée (recommandée)** : environ 3 Mo, minifiée, non débogable, signée avec la clé du projet |
| `dist/ArsenicNotify-0.4.0-debug.apk` | Version de secours (débogage) |

⚠️ Les deux versions sont signées avec des clés différentes. Pour passer de la version de débogage à la version optimisée, **désinstallez d'abord** Arsenic Notify (réglages et accès aux notifications à refaire). Les mises à jour suivantes de la version optimisée s'installeront ensuite par-dessus.

```bash
adb uninstall com.arsenic.notify
adb install dist/ArsenicNotify-0.4.0.apk
```

Vous pouvez aussi copier l'APK sur le téléphone et l'ouvrir. Dans ce cas, Android 13+ exige d'**autoriser les paramètres restreints** avant d'accorder l'accès aux notifications : *Fiche de l'app › ⋮ › Autoriser les paramètres restreints*. L'onglet ÉTAT y mène directement.

Désinstallation : `adb uninstall com.arsenic.notify`. Rien ne subsiste, ni sur le téléphone ni ailleurs.

## Utilisation rapide

1. **ÉTAT** : accordez l'accès aux notifications et la permission de publier.
2. **LABO** : publiez **A** puis **B**, et comparez l'icône à gauche de la carte. Refaites-le avec le délai 10 s, téléphone verrouillé.
3. Recevez un message Messenger ou Discord, puis **LABO › Publier une copie** pour comparer avec l'original.
4. **APPS › Messenger** : choisissez l'icône, le style et la couleur, et activez éventuellement la copie automatique.

Procédure complète, avec grille de résultats : **[docs/PROCEDURE_TEST_NOTHING_OS.md](docs/PROCEDURE_TEST_NOTHING_OS.md)**.

## Limitations

Voir **[docs/LIMITATIONS.md](docs/LIMITATIONS.md)**. Les principales :
- la copie est toujours attribuée à Arsenic Notify ;
- l'icône du lanceur peut être imposée par le système ;
- la taille des icônes n'est pas réglable ;
- l'original reste visible dans le volet en v0.1.0 ;
- l'interface n'a pas pu être testée sur appareil réel dans l'environnement de développement.

## Feuille de route

- **v0.2**, selon les résultats des tests :
  - remplacement optionnel (annulation de l'original), désactivé par défaut et réversible ;
  - canal sonore pour les copies ;
  - extraction des textes en ressources.
- **v0.3** :
  - profils exportables (fichier local) ;
  - règles par canal et par conversation ;
  - modules Gradle séparés (`core`, `icons`, `notify`).

## Licence

MIT — voir [LICENSE](LICENSE).

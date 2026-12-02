# Analyse de faisabilité — Arsenic Notify

> Objet : peut-on, **sans root ni déverrouillage du bootloader**, remplacer les grosses icônes colorées des notifications (en priorité sur l'écran de verrouillage) d'un téléphone Nothing sous Nothing OS 5.0 / Android 17 ?
>
> Méthode : lecture du SDK officiel Android 17 (`platforms;android-37.0` et `sources;android-37.0`, téléchargés depuis `dl.google.com`), de la documentation développeur, puis construction d'un prototype qui **mesure** sur l'appareil ce que l'analyse statique ne peut pas trancher.

---

## 0. Résultats mesurés sur l'appareil (Nothing OS 5.0, 1er décembre 2026)

Premiers tests de la v0.1.0 sur le téléphone, avec Instagram :

| Observation | Résultat |
|---|---|
| Copie en style conversation, volet ouvert : badge d'app | **Glyphe monochrome**, et non le logo coloré d'Instagram ni l'icône d'Arsenic. `EXTRA_PREFER_SMALL_ICON` est **respecté**. |
| Copie sur l'écran verrouillé (contenu sensible masqué) | Carte « Instagram · Nouvelle notification » avec le **glyphe blanc sur pastille rouge**. Aucun logo coloré. |
| Original sur l'écran verrouillé | Logo coloré du lanceur (comportement Android 17), mis en avant si l'app est dans les **« Notifications Essential »** de Nothing OS. |
| Écran verrouillé avec une app « Essential » | Les autres notifications, dont la copie, sont réduites à de simples icônes, en monochrome. |
| v0.1.0, style conversation | Photo du contact absente et titre « Instagram » : défaut corrigé en v0.1.1 (raccourci par conversation, photo retrouvée dans la notification). |

➡️ L'objectif principal est atteint techniquement : une notification **sans logo coloré** peut apparaître sur l'écran verrouillé de Nothing OS 5.0. Il reste à masquer l'original **uniquement sur l'écran verrouillé** (§ 6) et, le cas échéant, à retirer l'app d'origine des « Notifications Essential ».

## 1. Résumé

| Levier | Possible sans root ? | Effet réel attendu | Statut v0.1.0 |
|---|---|---|---|
| Lire les notifications (Messenger, Discord, Gmail, Messages) | **Oui** — `NotificationListenerService` + accord de l'utilisateur | Détection, structure, actions | Implémenté |
| Modifier la notification d'une autre app « sur place » | **Non** — aucune API | — | Impossible |
| Republier une copie avec notre icône | **Oui** | Copie attribuée à *Arsenic Notify* | Implémenté (Labo + copie auto optionnelle) |
| Garder « Ouvrir » et « Répondre » sur la copie | **Oui** — on réutilise les `PendingIntent` de l'app d'origine | Les actions arrivent dans l'app d'origine | Implémenté, **à valider sur l'appareil** |
| Afficher **notre glyphe** au lieu de l'icône du lanceur (Android 17) | **Oui** — `Notification.EXTRA_PREFER_SMALL_ICON` (API publique 37) | Glyphe monochrome dans la carte | **Confirmé sur Nothing OS 5.0** (§ 0) |
| Imposer une **icône de conversation** personnalisée | **Oui** (Android 11+) — MessagingStyle + raccourci longue durée | Photo (ou glyphe) en grand, badge monochrome | Confirmé ; photo et nom du contact depuis la v0.1.1 |
| Reprendre la **photo du contact** | **Partiellement** — seulement si l'app d'origine la place dans sa notification ; l'icône de son raccourci n'est pas lisible par une app tierce (`ShortcutInfo.getIcon` réservé au système) | Copie identique à l'original, sauf le badge | v0.1.1, indicateur « Photo du contact » dans le Labo |
| Afficher l'icône/le nom de Messenger sur la copie | **Non** — permissions système réservées | La copie porte le nom et (au pire) l'icône d'Arsenic | Impossible |
| Supprimer l'original pour ne garder que la copie | Oui (`cancelNotification`) | Remplacement complet | Option « Masquer l'original » depuis la v0.2.0 (désactivée par défaut) |
| Masquer l'original **seulement sur l'écran verrouillé** | **Oui**, par un réglage système que fait l'utilisateur | Seule la copie monochrome apparaît sur l'écran verrouillé | Documenté (§ 6) |
| Superposition graphique sur l'écran verrouillé | **Non** pour une app normale | — | Écarté |
| Changer la **taille** des icônes | **Non** (taille imposée par le système) | On ajuste seulement le remplissage du glyphe | Réglage « taille du glyphe » |
| ADB / Shizuku | Pas de gain démontré pour l'icône | Voir § 8 | Non implémenté |

**Conclusion.** Le remplacement « sur place » est impossible sans modifier le système, mais une solution réaliste existe. Arsenic **republie** la notification avec une apparence maîtrisée et laisse Android gérer l'original. Avec un réglage système, l'original peut être masqué sur l'écran verrouillé uniquement. Deux points restent à mesurer sur le Nothing Phone, et c'est le rôle exact de la v0.1.0 :

1. Nothing OS respecte-t-il `EXTRA_PREFER_SMALL_ICON` (variante B) ?
2. Le style conversation (variante C) donne-t-il le glyphe en grand sur l'écran verrouillé ?

---

## 2. Ce que fait Android 17 (source primaire : SDK API 37)

### 2.1 L'icône du lanceur remplace la petite icône dans les cartes

Dans les sources du SDK 37, la vue qui dessine l'icône d'une notification (`com.android.internal.widget.NotificationRowIconView`) connaît trois types d'icône :

```java
/** Represents the "small icon" provided by the developer when posting the notification. */
public static final int ICON_TYPE_SMALL_ICON = 0;
/** Represents the icon the way the app that posted the notification is displayed in the launcher. */
public static final int ICON_TYPE_LAUNCHER_ICON = 1;
/** Represents the icon of the app the notification originates from ... (bridged) */
public static final int ICON_TYPE_BRIDGED_ICON = 2;
```

et le fournisseur d'icône précise :

```java
/** Get the icon associated with the app that posted this notification. */
@Nullable Drawable getLauncherIcon();
```

C'est l'origine des « gros logos colorés ». Le choix entre petite icône et icône du lanceur est fait par l'interface système (SystemUI), qui ne fait pas partie du SDK et que Nothing peut modifier. La documentation tierce de OneSignal le confirme : *« Starting with Android 17 (API 37), Android shows your app's launcher icon on the notification instead of the small icon. The small icon still appears in the status bar. »*

**Conséquence 1.** Le **pack d'icônes monochrome** de Nothing (thème du lanceur) n'y change rien : SystemUI charge l'icône de l'application elle-même via le gestionnaire de paquets, pas l'icône thémée du lanceur.

**Conséquence 2.** Une notification republiée par Arsenic afficherait, au pire, l'icône du lanceur **d'Arsenic**. Ce n'est jamais celle de Messenger. C'est pourquoi l'icône d'Arsenic est elle-même minimaliste : un « A » blanc en matrice de points sur fond noir, avec un point rouge.

### 2.2 L'API publique pour revenir à la petite icône

Le fichier `android.jar` de l'API 37 contient bien la constante publique (vérifié avec `javap`) :

```java
/**
 * A boolean for {@link #extras} requesting that the notification card show the small icon
 * instead of the launcher app icon.
 */
@FlaggedApi(Flags.FLAG_PREFER_SMALL_ICON)
public static final String EXTRA_PREFER_SMALL_ICON = "android.app.preferSmallIcon";
```

Elle figure aussi dans le différentiel d'API officiel ([api_diff c-beta2](https://developer.android.com/sdk/api_diff/c-beta2/changes/android.app.Notification)). Arsenic la positionne sur ses copies : variante B du Labo, et réglage « Préférer la petite icône » d'un profil.

⚠️ **Incertitude assumée.** Un commit AOSP antérieur, consultable sur le miroir /e/OS (page non lisible lors de l'analyse, erreur 429), aurait réservé cette option à des applications spéciales. La version finale est publique dans le SDK, mais l'interface système est libre de l'ignorer, et rien ne documente le comportement de Nothing OS. **Seul un test sur l'appareil tranche** : comparer les variantes A et B.

### 2.3 Les autres « identités » sont réservées au système

- `Notification.EXTRA_SUBSTITUTE_APP_NAME` (remplacer le nom d'app de l'en-tête) exige une permission système (`SUBSTITUTE_NOTIFICATION_APP_NAME`, de niveau signature/privilégié).
- `BridgedNotificationMetadata` (afficher l'icône d'une autre app) : la javadoc d'API 37 indique *« Only preauthorized applications with bridging permissions can post bridged notifications. »*
- `NotificationManager.notifyAsPackage` ne fonctionne que si l'application cible a elle-même désigné un délégué (`setNotificationDelegate`). Messenger ou Discord ne le feront pas pour Arsenic.

➡️ Une copie est donc **toujours** attribuée à *Arsenic Notify*. L'en-tête affiche « Arsenic Notify • Messenger » : le nom de l'app d'origine est placé en sous-texte.

---

## 3. NotificationListenerService

**Possible :**
- recevoir chaque publication, mise à jour et suppression (`onNotificationPosted` / `onNotificationRemoved`, avec la raison) ;
- lire la structure : style, actions, `RemoteInput`, `PendingIntent`, visibilité ;
- lire le classement (`Ranking`), dont `getLockscreenVisibilityOverride()`, c'est-à-dire le réglage « écran de verrouillage » choisi par l'utilisateur pour l'app d'origine ;
- annuler une notification (`cancelNotification`) ou la mettre en attente (`snoozeNotification`).

**Impossible :** modifier l'icône, le texte ou la couleur d'une notification qui ne nous appartient pas.

**Contraintes :**
- L'accès est accordé manuellement par l'utilisateur. Sur Android 13+, un APK installé hors magasin doit d'abord être autorisé (« Autoriser les paramètres restreints »).
- Les versions récentes d'Android peuvent caviarder le contenu sensible (codes à usage unique, etc.) pour les écouteurs non approuvés.
- **Batterie** : le service ne s'exécute qu'en réaction aux événements du système. Arsenic n'ajoute ni minuteur, ni wakelock, ni service de premier plan, et filtre les apps non concernées dès la première ligne.

## 4. Recréer la notification : `Notification.Builder` / `NotificationCompat`

Ce qu'Arsenic recopie, en mémoire vive uniquement :
- le titre, le texte, le texte long et les lignes « Inbox » ;
- le `MessagingStyle`, avec ses messages, ses interlocuteurs, le titre de conversation et le mode groupe ;
- l'heure ;
- les **actions d'origine** : mêmes `PendingIntent`, `RemoteInput` compris ;
- l'intention d'ouverture (`contentIntent`) ;
- la visibilité (voir § 6).

Ce qu'Arsenic ne recopie pas, volontairement :
- les pièces jointes (URI appartenant à l'app d'origine) ;
- les avatars non bitmap. Android refuse qu'une app publie des URI qu'elle ne peut pas lire ; ces icônes sont donc rechargées localement en bitmap, ou écartées ;
- l'intention de suppression (`deleteIntent`). Balayer la copie ne doit rien signaler à Messenger.

**Réponse rapide.** Quand l'utilisateur répond depuis la copie, l'interface système remplit le `RemoteInput` et envoie le `PendingIntent` **de Messenger** : la réponse part par Messenger. Messenger met ensuite à jour sa propre notification, Arsenic reçoit cette mise à jour et actualise la copie, ce qui efface l'indicateur d'envoi.
⚠️ Ce comportement dépend de l'app d'origine et doit être vérifié sur l'appareil (étape 6 de la procédure).

**Anti-doublons et anti-boucles** (`MirrorRegistry`, `MirrorEngine.skipReason`) :
- Arsenic ignore ses propres notifications et toute notification portant le marqueur `IS_MIRROR`.
- Chaque original garde le même identifiant de copie à chaque mise à jour.
- Une mise à jour au contenu identique (même empreinte) est ignorée.
- Sont aussi ignorés : les résumés de groupe, les notifications persistantes et de service, et les lecteurs multimédias.
- Quand l'original disparaît, la copie est retirée. Au redémarrage du service, les copies orphelines sont supprimées.

## 5. Petite icône, grande icône, RemoteViews

- **`setSmallIcon(Icon)`** : Android utilise **uniquement le canal alpha**, et l'icône est teintée par le système. Arsenic génère donc un masque blanc, qui peut venir de trois sources : la couche monochrome officielle de l'app (icônes à thème), un glyphe intégré, ou un PNG/SVG importé et converti par seuil d'Otsu. Sur Android 17, ce masque n'est visible **dans la carte** que si l'option du § 2.2 est respectée. Il reste toujours visible dans la barre d'état et l'AOD.
- **`setColor`** teinte la petite icône dans la carte. D'après OneSignal, cette couleur d'accent peut disparaître sous Android 17 quand l'icône du lanceur est affichée.
- **`setLargeIcon`** : vignette affichée à droite, à taille fixe. Elle ne remplace pas l'icône de gauche.
- **Taille** : aucune API publique ne change la taille d'affichage des icônes. Le réglage « taille du glyphe » ne fait qu'ajuster son remplissage dans le cadre imposé.
- **RemoteViews (vues personnalisées)** : depuis Android 12, les notifications à vue personnalisée sont toujours encadrées par le modèle système, en-tête et icône d'app compris, avec une hauteur limitée. Elles ne permettent donc **pas** de supprimer ou remplacer l'icône système. Piste écartée.

## 6. Écran de verrouillage — la stratégie retenue

0. **Nom et photo du contact (v0.1.1).** Chaque conversation recopiée reçoit son propre raccourci :
   - son **libellé** est le nom de la conversation fourni par le système (`Ranking.getConversationShortcutInfo().getShortLabel()`) ;
   - son **icône** est la photo du contact trouvée dans la notification d'origine. Elle est cherchée dans cet ordre : avatar de l'expéditeur du `MessagingStyle`, grande icône, icône de conversation, liste de personnes.
   - Le système enregistre les raccourcis sur le disque. Arsenic **supprime donc ce raccourci dès que la copie disparaît**, et purge au redémarrage du service les raccourcis devenus orphelins.
1. **Variante C, style conversation.** Depuis Android 11, une notification `MessagingStyle` liée à un **raccourci longue durée** est affichée comme une conversation : l'icône principale est alors celle du raccourci, publié par Arsenic avec le glyphe sur fond noir. C'est la piste la plus prometteuse pour obtenir un logo monochrome **en grand** sur l'écran verrouillé. Les raccourcis portent le **nom de l'application** (« Messenger »), jamais celui d'un contact, car le système les enregistre sur le disque.
2. **Confier les alertes à la copie (v0.1.2, recommandé)** :
   - l'utilisateur règle l'app d'origine sur **« Silencieux »** dans les paramètres Android. L'original ne sonne plus, ne s'affiche plus en bannière, descend dans la section « Silencieuses » et peut être masqué de la barre d'état et de l'écran verrouillé par les réglages système ;
   - la copie est publiée sur un canal **« Alerte · <app> »** d'importance haute : son, vibration et bannière, avec le glyphe ;
   - chaque nouveau message reçu réalerte (les messageries mettent à jour la même notification), sauf si l'app d'origine demande une alerte unique ou si le dernier message vient de l'utilisateur.
   Rien n'est supprimé : l'original reste accessible en bas du volet.
3. **Masquer l'original uniquement sur l'écran verrouillé**, par un réglage de l'utilisateur et sans rien supprimer :
   - Dans *Paramètres › Notifications › Messenger › (catégorie) › Écran de verrouillage*, choisir « Ne pas afficher », si Nothing OS propose cette option.
   - Dans le profil Arsenic de Messenger, désactiver « Respecter la visibilité d'origine » et activer « Copie automatique ».
   - Résultat attendu : dans le volet, l'original et la copie sont visibles ; sur l'écran verrouillé, seule la copie monochrome apparaît.
3 bis. **Niveau des copies (v0.3.0)** : calqué sur l'importance du canal d'origine (`Ranking.getImportance()`). Silencieuse → canal « Discrète » ; normale → canal « Son » ; haute → canal « Alerte » (bannière). Aucune app ne devient plus bruyante qu'à l'origine.
4. **Sécurité de l'écran de verrouillage : rien n'est contourné.**
   - Une copie n'est jamais **plus visible** que ce que l'application d'origine a déclaré : si elle dit `SECRET`, la copie reste `SECRET` (`LockscreenPolicy`, testé).
   - Les réglages système globaux restent appliqués par Android à la copie : « masquer le contenu sensible » utilise sa version publique (« Messenger — Nouvelle notification »), et « ne pas afficher de notifications » la masque.
   - Chaque application source a son **propre canal « Miroir · <app> »**, réglable dans les paramètres système.

## 6 bis. Widgets, thème du système

- **Un widget ne peut pas modifier les notifications** : il s'affiche sur l'écran d'accueil et n'a aucune prise sur les bannières, le volet ou l'écran verrouillé.
- Arsenic pourrait proposer un widget « fil de notifications » monochrome (matrice de points) sur l'écran d'accueil. Ce serait un complément, pas un remplacement.
- Le seul réglage système qui décolore tout est le **mode niveaux de gris** (Accessibilité › Correction des couleurs). Il supprime aussi le rouge du thème.

## 7. Superpositions graphiques

La javadoc de `TYPE_APPLICATION_OVERLAY` (SDK 37) indique que ces fenêtres s'affichent *« above all activity windows … but below critical system windows like the status bar or IME »*. L'écran de verrouillage appartient à ces fenêtres système : une application normale ne peut donc pas dessiner par-dessus.

Seul un service d'accessibilité pourrait y parvenir. Ce serait une permission très intrusive, fragile (positions dépendantes de SystemUI) et contraire à l'esprit de la demande (« ne pas contourner les mécanismes de sécurité »). **Piste écartée.**

## 8. ADB et Shizuku

| Idée | Verdict |
|---|---|
| `cmd notification allow_listener` | Remplace seulement le geste manuel d'autorisation. Utile en développement, pas un gain fonctionnel. |
| Remplacer l'assistant de notifications (`cmd notification allow_assistant`) | Les ajustements possibles (`Adjustment.KEY_*` : importance, réponses suggérées, type, résumé…) **ne touchent pas aux icônes**. Cela ferait perdre les fonctions de l'assistant système. Écarté. |
| Publier « en tant que » Messenger via le shell | Impossible : `notifyAsPackage` exige la délégation par l'app cible. |
| Modifier l'indicateur système qui active l'icône du lanceur | Ces indicateurs (aconfig) sont généralement figés en lecture seule sur les builds de production. Non documenté pour Nothing OS, non démontré. Écarté. |
| Surcouches de ressources « fabriquées » (Shizuku) | Elles ne changent que des valeurs simples (couleurs, dimensions…). Elles pourraient peut-être agir sur la **taille** des icônes, pour **toutes** les notifications, mais pas sur l'icône du lanceur, qui vient du gestionnaire de paquets. Effet système global, potentiellement instable selon les versions. **Non implémenté** : piste exploratoire seulement. |

➡️ Rien ne démontre aujourd'hui une possibilité **réelle** supplémentaire pour l'objectif « icône monochrome ». Conformément à la demande, ADB/Shizuku ne sont pas utilisés.

## 9. Nothing OS 5.0

Nothing OS 5.0 est basé sur Android 17 ([Android Central](https://www.androidcentral.com/apps-software/android-os/nothing-os-5-0-drops-with-android-17-and-on-device-app-building), [Droid Life](https://www.droid-life.com/2026/08/26/nothing-os-5-0-has-insane-amount-of-changes-heres-the-rollout-schedule/)). Les nouveautés publiées (horloges d'écran verrouillé, volet notifications/réglages séparé, Live Updates, teinte des icônes du lanceur) ne documentent **aucune** option d'icône de notification. SystemUI étant modifiable par Nothing, aucune hypothèse n'est faite : le Labo, l'onglet Diagnostic et la [procédure de test](PROCEDURE_TEST_NOTHING_OS.md) servent à mesurer le comportement réel.

## 10. Sources

- SDK Android 37 : `platforms;android-37.0/android.jar` (constante `EXTRA_PREFER_SMALL_ICON`) ; `sources;android-37.0` (`android/app/Notification.java`, `com/android/internal/widget/NotificationRowIconView.java`, `android/view/WindowManager.java`, `android/service/notification/Adjustment.java`, `NotificationListenerService.java`).
- [Différentiel d'API Android 17 — Notification](https://developer.android.com/sdk/api_diff/c-beta2/changes/android.app.Notification)
- [OneSignal — Notification icons (comportement Android 17)](https://documentation.onesignal.com/docs/notification-icons)
- [Android Developers — Conversations](https://developer.android.com/develop/ui/views/notifications/conversations)
- [Android Developers — NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService)
- [Miroir AOSP /e/OS — commit « opting in to show the small icon »](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/9e69776490427688a0f48a810c051822f6679212) (non lu, cité pour l'incertitude)
- Nothing OS 5.0 : [Android Central](https://www.androidcentral.com/apps-software/android-os/nothing-os-5-0-drops-with-android-17-and-on-device-app-building), [Droid Life](https://www.droid-life.com/2026/08/26/nothing-os-5-0-has-insane-amount-of-changes-heres-the-rollout-schedule/), [Beebom](https://gadgets.beebom.com/guides/nothing-os-5-0-features-list)

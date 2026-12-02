# Procédure de test — Nothing OS 5.0 (Android 17)

Durée : environ 30 minutes. Matériel : le Nothing Phone, un second appareil (ou un ami) pour envoyer des messages Messenger et Discord, et éventuellement un PC avec ADB.

Notez chaque observation dans le **tableau de résultats** en fin de document. Des captures d'écran du volet et de l'écran verrouillé seront précieuses.

---

## 0. Préparation

1. **Installation** (au choix) :
   - **ADB** (recommandé, évite l'étape « paramètres restreints ») :
     `adb install -r ArsenicNotify-0.1.0-debug.apk`
   - **Fichier** : copiez l'APK sur le téléphone, ouvrez-le, autorisez l'installation depuis cette source.
2. Ouvrez **Arsenic Notify**. L'onglet **ÉTAT** affiche trois lignes rouges.
3. **Accorder l'accès** : l'interrupteur « Arsenic Notify » s'affiche. Activez-le et confirmez.
   - Interrupteur grisé ? Revenez dans Arsenic, touchez **Fiche de l'app**, puis menu **⋮** › **Autoriser les paramètres restreints**, et recommencez.
4. **Autoriser les notifications** (permission Android 13+).
5. Vérifiez que les trois lignes sont blanches et que l'indicateur en haut à droite affiche **ACTIF**.
6. Onglet **DIAG** : notez « Android … · API … » et la ligne « Build ». Attendu : API 37 et « Nothing OS détecté : oui ».

## 1. Référence : la notification d'origine

1. Depuis le second appareil, envoyez un message **Messenger** au téléphone, écran **déverrouillé**.
2. Observez le volet. Pastille de gauche : icône colorée de Messenger ou icône monochrome ? → **R1**.
3. Verrouillez le téléphone et envoyez un second message. Observez l'écran verrouillé et l'AOD → **R2**.
4. Faites de même avec **Discord** → **R3**.
5. Dans **LABO › Notifications réelles détectées**, chaque carte montre trois choses : la petite icône d'origine, l'icône du lanceur et l'icône Arsenic. Elle indique aussi le style, le nombre d'actions et de réponses rapides, et si le système la classe comme « conversation ». Notez ces valeurs → **R4**.

## 2. Variantes A–D dans le volet

Dans **LABO**, profil « Messenger », délai « Immédiat » :

| Test | Action | Question |
|---|---|---|
| A | Publier A | Quelle icône à gauche : le « A » matriciel du lanceur Arsenic, ou le glyphe éclair ? → **R5** |
| B | Publier B | Même question. Si c'est le **glyphe**, `EXTRA_PREFER_SMALL_ICON` est respecté → **R6** |
| C | Publier C | L'icône principale est-elle le glyphe sur fond noir, et où est le badge d'app ? → **R7** |
| D | Publier D | Une grande icône apparaît-elle à droite, et à quelle taille ? → **R8** |

Dépliez chaque notification (glisser vers le bas) et notez les différences éventuelles entre vue réduite et vue dépliée.

## 3. Variantes sur l'écran de verrouillage (priorité absolue)

1. **LABO** : délai **10 s**.
2. Touchez **Publier B**, puis **verrouillez immédiatement** le téléphone (bouton latéral).
3. Attendez l'arrivée de la notification. Observez l'écran allumé puis l'AOD → **R9**.
4. Recommencez avec **C** → **R10**, puis avec **A** pour comparer → **R11**.
5. Si l'écran ne s'allume pas tout seul, appuyez sur le bouton latéral : l'important est la carte affichée.

## 4. Copie d'une vraie notification

1. Recevez un message Messenger. Dans **LABO**, sur la carte détectée, touchez **Publier une copie**.
2. Comparez dans le volet l'original et la copie, l'un au-dessus de l'autre → **R12**.
3. Avec un délai de 10 s, publiez une copie puis verrouillez : comparez sur l'écran verrouillé → **R13**.

## 5. Actions préservées

Sur la **copie** :
1. Touchez la notification : la **bonne conversation** s'ouvre-t-elle dans Messenger ? → **R14**
2. **Répondre** depuis la copie : le message part-il, et la copie se met-elle à jour sans rester bloquée sur l'indicateur d'envoi ? → **R15**
3. Autres actions (« Marquer comme lu », « J'aime »…) → **R16**
4. Ouvrez la conversation dans Messenger : l'original **et** la copie disparaissent-ils ? → **R17**

Refaites 1 à 3 avec **Discord** → **R18**.

## 6. Scénario cible : seule la copie sur l'écran verrouillé

> Si l'app d'origine figure dans les **« Notifications Essential »** de Nothing OS, retirez-la de cette liste. Sinon, sa carte colorée reste en tête de l'écran verrouillé, et la copie peut y être réduite à une icône.

1. **APPS › Messenger** :
   - activez **Personnalisation** et **Copie automatique** ;
   - laissez « Préférer la petite icône » activé ;
   - selon les résultats R9 et R10, activez ou non le **Style conversation** ;
   - désactivez **Respecter la visibilité d'origine**.
2. Touchez **Réglages notifications de Messenger**. Pour chaque catégorie de messages, cherchez l'option **Écran de verrouillage**, puis choisissez **Ne pas afficher**. Notez si Nothing OS propose cette option → **R19**.
3. Verrouillez, puis envoyez-vous un message Messenger.
4. Attendu : sur l'écran verrouillé, **seule la copie monochrome** apparaît ; dans le volet déverrouillé, les deux → **R20**.
5. Vérifiez l'absence de doublon à chaque nouveau message de la même conversation (une seule copie, mise à jour) → **R21**.

> Pour revenir en arrière : réactivez « Écran de verrouillage › Tout afficher » dans les réglages de Messenger, puis désactivez la copie automatique.

## 6 bis. Variante : la copie prend le relais des alertes (v0.1.2)

1. **APPS › Instagram** (ou Messenger) : activez **La copie prend le relais des alertes**.
2. Touchez **Rendre … silencieux** et réglez chaque catégorie de messages sur **Silencieux**.
3. Dans *Paramètres › Notifications*, masquez les notifications silencieuses dans la barre d'état et sur l'écran verrouillé, si l'option existe.
4. Téléphone **déverrouillé**, recevez un message. Attendu : une seule bannière, celle de la copie, avec le glyphe, le son et la vibration → **R24**.
5. Recevez un 2ᵉ message dans la même conversation : la copie réalerte-t-elle ? Répondez depuis la copie : elle ne doit **pas** réalerter → **R25**.

## 7. Variantes visuelles

Dans **APPS › Messenger**, testez **Matrice de points**, les couleurs, **Importer PNG/SVG** et la **taille du glyphe**, puis republiez le test B ou C → **R22**.

## 8. Diagnostic et batterie

1. **DIAG › Copier le rapport** : le rapport ne contient **aucun** titre ni texte de message. Vous pouvez le coller pour analyse.
2. Batterie : après 24 h d'utilisation normale avec la copie automatique, ouvrez *Paramètres › Batterie › Utilisation par app* et notez la part d'Arsenic → **R23**.

---

## Tableau de résultats

| Réf. | Observation | Résultat |
|---|---|---|
| R1 | Icône de l'original dans le volet (Messenger) | |
| R2 | Icône de l'original, écran verrouillé et AOD | |
| R3 | Idem pour Discord | |
| R4 | Style, actions, conversation, photo du contact disponible (LABO) | |
| R5 | Test A : icône dans le volet | |
| R6 | Test B : glyphe respecté ? (**clé**) | |
| R7 | Test C : icône de conversation | |
| R8 | Test D : grande icône | |
| R9 | Test B, écran verrouillé (**clé**) | |
| R10 | Test C, écran verrouillé (**clé**) | |
| R11 | Test A, écran verrouillé | |
| R12 | Copie réelle contre original, volet | |
| R13 | Copie réelle contre original, écran verrouillé | |
| R14 | Ouverture de la conversation | |
| R15 | Réponse rapide depuis la copie | |
| R16 | Autres actions | |
| R17 | Retrait de la copie quand l'original disparaît | |
| R18 | Actions Discord | |
| R19 | Option « Écran de verrouillage » par catégorie disponible ? | |
| R20 | Seule la copie sur l'écran verrouillé ? | |
| R21 | Absence de doublons | |
| R22 | Rendu matriciel, import, couleurs | |
| R23 | Consommation batterie sur 24 h | |
| R24 | Bannière : seule la copie (glyphe) surgit ? | |
| R25 | Réalerte sur nouveau message, pas sur sa propre réponse | |

**Décision pour la v0.2** : si R6/R9 ou R10 sont positifs et R14/R15 fonctionnent, le remplacement automatique (avec annulation de l'original) devient envisageable, désactivé par défaut et réversible.

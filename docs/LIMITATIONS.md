# Limitations techniques identifiées

## Imposées par Android (aucun contournement sans root)

1. **Modification sur place impossible.** Une application ne peut pas changer l'icône, la couleur ou le texte d'une notification publiée par une autre application. Arsenic ne peut que **republier** une copie.
2. **Identité de l'émetteur.** La copie est attribuée à *Arsenic Notify* : nom dans l'en-tête, canal, groupe, et paramètres « Ne pas déranger ». Afficher le nom ou l'icône de Messenger demande des permissions système (`SUBSTITUTE_NOTIFICATION_APP_NAME`, notifications « bridged », délégation `notifyAsPackage`).
3. **Icône du lanceur sous Android 17.** Par défaut, la carte montre l'icône du lanceur de l'app qui publie, donc celle d'Arsenic pour les copies. L'option publique `EXTRA_PREFER_SMALL_ICON` demande la petite icône, mais l'interface système (Nothing OS) peut l'ignorer : **à mesurer** (tests A/B).
4. **Taille des icônes non réglable.** Les dimensions sont fixées par le modèle système. Arsenic ajuste seulement le remplissage du glyphe.
5. **Petite icône monochrome uniquement.** Android n'utilise que l'opacité. La couleur est appliquée par `setColor`, qui peut être ignorée dans la carte quand l'icône du lanceur s'affiche (Android 17). La barre d'état et l'AOD restent blancs.
6. **RemoteViews inutiles.** Depuis Android 12, les vues personnalisées restent encadrées par le modèle système, icône comprise.
7. **Pas de superposition sur l'écran verrouillé** pour une application normale (`TYPE_APPLICATION_OVERLAY` reste sous les fenêtres système).
8. **Accès aux notifications manuel.** Sur un APK installé hors magasin (Android 13+), il faut autoriser les « paramètres restreints ».
9. **Contenu caviardé.** Les versions récentes d'Android peuvent masquer certains contenus sensibles (codes à usage unique…) aux écouteurs non approuvés. La copie reprendra alors le texte caviardé.
10. **Historique des notifications système.** S'il est activé par l'utilisateur, Android y conserve aussi les copies, comme les originaux. Arsenic n'en a pas le contrôle.

## Liées à la recréation

11 bis. **Masquer l'original (v0.2.0, option).**
    - Une notification masquée ne peut pas être restaurée.
    - Si le message est lu ailleurs (ordinateur), l'app d'origine ne peut plus retirer sa notification, puisqu'elle l'est déjà : la copie reste jusqu'à ce qu'on la balaie.
    - L'original peut encore sonner et s'afficher une fraction de seconde avant d'être masqué. Pour l'éviter, réglez-le sur « Silencieux » et confiez les alertes à la copie.
    - Retirer une notification signale à l'app d'origine qu'elle a été « effacée », comme un balayage.
11. **Doublon visible dans le volet** sans l'option ci-dessus : l'original est conservé. On peut le masquer **uniquement sur l'écran verrouillé** par un réglage système de l'app d'origine (voir FAISABILITE.md § 6), si Nothing OS expose ce réglage par catégorie.
12. **Pièces jointes non recopiées.** Images et autocollants restent dans l'original ; la copie affiche « 📎 ».
13. **Photo du contact.** Elle n'est reprise que si l'app d'origine la place **dans sa notification** (avatar de l'expéditeur, grande icône…). Si l'app ne la fournit que via son propre raccourci, Android ne permet pas à une app tierce de la lire. La copie affiche alors le glyphe. L'onglet LABO indique, pour chaque notification reçue, si une photo est disponible. Les photos fournies sous forme d'URI sont rechargées en bitmap si elles sont lisibles, sinon omises.
13 bis. **Raccourcis de conversation.** Pendant qu'une copie est affichée, son raccourci (nom et photo du contact) est conservé par le système, comme pour l'app d'origine. Il est supprimé dès que la copie disparaît.
13 ter. **« Notifications Essential » de Nothing OS.** Une app marquée « Essential » garde sa carte (colorée) en tête de l'écran verrouillé, et les autres notifications peuvent y être réduites à des icônes. Pour ne voir que la copie, retirez l'app d'origine de cette liste.
14. **Réponse rapide.** Elle part bien par l'app d'origine (même `PendingIntent`), mais la mise à jour de la copie dépend de la mise à jour de l'original par cette app. **À vérifier par app.**
14 bis. **Toutes les apps (v0.3.0).** Les catégories sensibles ne sont jamais touchées (appels, alarmes, minuteurs, navigation, médias, plein écran, système). Une app qui n'utilise pas ces catégories pour une notification urgente peut néanmoins être remplacée : désactivez-la alors dans l'onglet APPS.
15. **Sons.** Par défaut, les canaux « Miroir » sont silencieux, pour ne pas doubler l'alerte de l'original. Avec l'option « La copie prend le relais des alertes », la copie utilise un canal « Alerte » sonore, et l'original doit alors être réglé sur « Silencieux » à la main. Arsenic ne peut pas modifier les réglages d'une autre app.
15 bis. **Changer de son (v0.4.0).** Android ne permet pas à une app de modifier le son d'un canal existant. Arsenic crée donc un canal par son et supprime l'ancien. Les copies affichées à ce moment-là disparaissent (les originaux ne sont pas concernés), et les réglages faits à la main sur l'ancien canal (vibration, etc.) sont perdus.
16. **« Ne pas déranger ».** Les exceptions accordées à Messenger ne s'appliquent pas à Arsenic. Il faut les configurer séparément.
17. **Regroupement automatique.** Au-delà de quelques copies, Android les regroupe sous un résumé « Arsenic Notify ».
18. **Raccourcis de conversation.** Pour les copies réelles, un raccourci est publié par conversation, et supprimé avec la copie. Le Labo publie en plus un raccourci par app, sans donnée personnelle. Tant qu'une copie est affichée, son raccourci (nom du contact) est visible dans l'appui long sur l'icône d'Arsenic. Android ne permet pas de le masquer : un raccourci exclu du lanceur n'est pas publié du tout.
19. **Démarrage à froid.** Pendant quelques millisecondes après le lancement du processus, les profils ne sont pas encore lus. Une notification d'une app **non prioritaire** arrivant exactement à ce moment n'est pas traitée. Les quatre apps prioritaires sont toujours observées.
20. **Délai du Labo.** Le délai de 10/30 s s'appuie sur un minuteur en mémoire. Il est fiable quand le service d'écoute est actif (processus lié par le système). Si le service est inactif, Android peut figer l'app en arrière-plan.

## Liées à cet environnement de développement

21. **Tests sur appareil partiels.** L'environnement de compilation n'avait pas accès à la virtualisation (KVM). Les premiers tests sur le Nothing Phone sont consignés dans FAISABILITE.md § 0 ; le reste de la procédure reste à dérouler. Ce qui a été vérifié automatiquement :
    - compilation debug et release (R8) ;
    - 25 tests unitaires (logique pure) ;
    - 6 tests d'intégration du moteur de copie sous Robolectric (photo, nom, badge, doublons, nettoyage des raccourcis) ;
    - 2 tests d'interface sous Robolectric (SDK 35), qui lancent la vraie `MainActivity` et capturent chaque écran ;
    - Android Lint ;
    - les permissions de l'APK.
22. **Consommation batterie non mesurée.** L'architecture est conçue pour être sobre (événements uniquement, cache d'icônes), mais aucune mesure sur appareil n'a été faite.
23. **Cible SDK 36.** Le projet compile avec le SDK 36 et AGP 8.13 (versions stables éprouvées). La constante Android 17 est utilisée par sa valeur littérale (`"android.app.preferSmallIcon"`), identique à celle du SDK 37. Passer à `compileSdk 37` demandera AGP 9.

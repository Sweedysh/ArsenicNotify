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

11. **Doublon visible dans le volet** en v0.1.0 : l'original n'est jamais supprimé. On peut le masquer **uniquement sur l'écran verrouillé** par un réglage système de l'app d'origine (voir FAISABILITE.md § 6), si Nothing OS expose ce réglage par catégorie.
12. **Pièces jointes non recopiées.** Images et autocollants restent dans l'original ; la copie affiche « 📎 ».
13. **Avatars.** Par défaut, ils sont remplacés par le glyphe monochrome (option). Les avatars d'origine fournis sous forme d'URI sont rechargés en bitmap s'ils sont lisibles, sinon omis.
14. **Réponse rapide.** Elle part bien par l'app d'origine (même `PendingIntent`), mais la mise à jour de la copie dépend de la mise à jour de l'original par cette app. **À vérifier par app.**
15. **Sons.** Les canaux « Miroir » sont silencieux, pour ne pas doubler l'alerte de l'original. Si l'original est un jour supprimé (v0.2), il faudra un canal sonore.
16. **« Ne pas déranger ».** Les exceptions accordées à Messenger ne s'appliquent pas à Arsenic. Il faut les configurer séparément.
17. **Regroupement automatique.** Au-delà de quelques copies, Android les regroupe sous un résumé « Arsenic Notify ».
18. **Raccourcis de conversation.** Le style conversation publie un raccourci par app source (« Messenger », « Discord »…). Ils apparaissent dans l'appui long sur l'icône d'Arsenic et ne contiennent aucune donnée personnelle.
19. **Démarrage à froid.** Pendant quelques millisecondes après le lancement du processus, les profils ne sont pas encore lus. Une notification d'une app **non prioritaire** arrivant exactement à ce moment n'est pas traitée. Les quatre apps prioritaires sont toujours observées.
20. **Délai du Labo.** Le délai de 10/30 s s'appuie sur un minuteur en mémoire. Il est fiable quand le service d'écoute est actif (processus lié par le système). Si le service est inactif, Android peut figer l'app en arrière-plan.

## Liées à cet environnement de développement

21. **Pas de test sur appareil réel ni sur émulateur.** L'environnement de compilation n'avait pas accès à la virtualisation (KVM). Le comportement de Nothing OS est donc **à mesurer** avec la procédure fournie. Ce qui a été vérifié :
    - compilation debug et release (R8) ;
    - 25 tests unitaires (logique pure) ;
    - 2 tests d'interface sous Robolectric (SDK 35), qui lancent la vraie `MainActivity` et capturent chaque écran ;
    - Android Lint ;
    - les permissions de l'APK.
22. **Consommation batterie non mesurée.** L'architecture est conçue pour être sobre (événements uniquement, cache d'icônes), mais aucune mesure sur appareil n'a été faite.
23. **Cible SDK 36.** Le projet compile avec le SDK 36 et AGP 8.13 (versions stables éprouvées). La constante Android 17 est utilisée par sa valeur littérale (`"android.app.preferSmallIcon"`), identique à celle du SDK 37. Passer à `compileSdk 37` demandera AGP 9.

# Clé de signature (version optimisée)

`arsenic-release.p12.enc` est la clé de signature de l'APK « release », **chiffrée** (AES-256-CBC, PBKDF2, 600 000 itérations).
Sans la phrase secrète, elle est inutilisable. La phrase secrète n'est **jamais** stockée dans ce dépôt : gardez-la dans votre gestionnaire de mots de passe.

Pourquoi la garder ? Android n'accepte une mise à jour que si elle est signée avec **la même clé**. Sans elle, il faut désinstaller l'app (et perdre ses réglages) avant d'installer une nouvelle version.

## Signer une nouvelle version

```bash
# 1. Déchiffrer la clé (hors du dépôt)
openssl enc -d -aes-256-cbc -pbkdf2 -iter 600000 \
  -in signing/arsenic-release.p12.enc -out ~/arsenic-release.p12
# (la phrase secrète est demandée)

# 2. Créer keystore.properties à la racine du projet (ignoré par Git)
cat > keystore.properties <<PROPS
storeFile=/chemin/vers/arsenic-release.p12
storePassword=<phrase secrète>
keyAlias=arsenic
keyPassword=<phrase secrète>
PROPS

# 3. Compiler la version optimisée signée
./gradlew assembleRelease   # → app/build/outputs/apk/release/app-release.apk
```

Empreinte SHA-256 du certificat : `4A:91:1D:A4:07:FD:B9:DC:44:8A:0E:09:1E:11:A0:3C:91:9A:14:E2:3F:FF:1B:E3:23:58:E8:85:89:A3:73:7A`

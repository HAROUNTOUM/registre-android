# Registre Android

Application Android de **Registre**, la gestion des absences par cartes RFID de l'ESTIN. Elle utilise l'API
`/api/v1/` du projet [SCRUM](https://github.com/HAROUNTOUM/SCRUM) (contrat : `docs/charte-api.md`, choix : `docs/adr/ADR-007.md`).

![Connexion, espace étudiant, espace enseignant et tableau de bord (données simulées)](docs/captures.jpg)

**Installer :** télécharger l'APK depuis les [releases](https://github.com/HAROUNTOUM/registre-android/releases/latest) (Android 8 ou plus récent).

| Rôle | Dans l'application |
|---|---|
| Étudiant | Assiduité par matière, absences, justificatifs avec photo ou PDF |
| Enseignant | Séances, liste de présence, clôture, heures du mois |
| Administrateur | Tableau de bord, séances (annuler, rattraper, corriger), justificatifs, absences, alertes, heures, pointages |

Les données, les imports, les exports et les paramètres se gèrent sur le site. Le téléphone ne sert pas à pointer.

## Compiler

Il faut un JDK 21 et le SDK Android (plateforme 37.1). Indiquer le SDK dans `local.properties` (`sdk.dir=…`).

```bash
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug testDebugUnitTest
./gradlew connectedDebugAndroidTest  # avec un émulateur ou un téléphone branché
```

## Essayer avec un serveur local

Dans le dossier du projet SCRUM :

```bash
export DJANGO_DEBUG=1 DJANGO_DEMO_ACCESS=1 DJANGO_ALLOWED_HOSTS=10.0.2.2,127.0.0.1
python manage.py migrate && python manage.py seed_demo
python manage.py runserver 127.0.0.1:8000
```

La version de développement vise `http://10.0.2.2:8000`, l'adresse de l'ordinateur vue depuis l'émulateur.
Avec un téléphone branché en USB : `adb reverse tcp:8000 tcp:8000`, puis choisir `http://127.0.0.1:8000`.

## Adresse du serveur

Elle se change depuis l'écran de connexion (« Serveur : … »), ce qui ferme la session. L'adresse par défaut de la
version publiée se choisit à la compilation : `-Pregistre.serverUrl=https://registre.exemple.dz`.
La version publiée refuse le HTTP.

## Connexion Google

Le serveur doit définir `GOOGLE_CLIENT_ID` (client « Application Web »). Dans le même projet Google Cloud, créer aussi
un client OAuth **Android** avec l'identifiant `dz.estin.registre` et l'empreinte SHA-1 de la clé de signature.
Il en faut un par clé : développement et publication.

## Publier

Créer `keystore.properties` à la racine (jamais versionné), puis `./gradlew assembleRelease` :

```properties
storeFile=/chemin/registre.jks
storePassword=…
keyAlias=registre
keyPassword=…
```

Garder une copie de la clé en lieu sûr : sans elle, aucune mise à jour ne pourra remplacer l'application installée.

## Organisation

- `core/network` : API, erreurs, adresse du serveur et jeton
- `core/session` : session chiffrée par une clé du Keystore Android
- `core/ui` : thème, composants et modèles d'écran partagés
- `auth`, `student`, `teacher`, `admin`, `notifications` : les écrans

Les documents téléchargés sont effacés du cache à la déconnexion.

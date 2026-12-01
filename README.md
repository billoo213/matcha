# Launcher Matcha (Android)

Projet Android natif en Java, préparé pour un build APK via GitHub Actions.

## Build GitHub

1. Créer un dépôt GitHub et y envoyer le contenu de cette archive.
2. Ajouter l'image de fond personnelle sous `app/src/main/res/drawable-nodpi/fond1.png`.
   Le fichier image n'est pas inclus dans cette archive, car il n'était pas fourni avec le document source.
   L'application possède un fond de secours si cette image est absente.
3. Ouvrir l'onglet **Actions**. Le workflow `Build Launcher Matcha` se déclenche après le push sur `main`/`master`.
4. Télécharger l'artefact `Launcher-Matcha-debug` à la fin du workflow.

## Configuration incluse

- Android Gradle Plugin 9.0.0
- Gradle 9.6.0 via GitHub Actions
- Java 21 pour le workflow
- SDK Android compile/target 36, minSdk 26
- Package : `com.matcha.launcher`

## Important

Le code est assemblé à partir du document de projet fourni. Il n'a pas été compilé ni testé dans cet environnement.

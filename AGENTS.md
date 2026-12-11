# Instructions du dépôt

## Périmètre

Application Android personnelle, hors Play Store, qui convertit un fil SMS en
PDF. Interface en français. Aucune permission Internet ne doit être ajoutée :
les messages restent sur l'appareil.

## Build

Les commandes passent par le wrapper Gradle fourni. Le cache de la machine de
développement ne contient pas le moteur lint 32.5.1 attendu par AGP : ne pas
lancer `lintRelease` localement, il échoue hors ligne. Utiliser :

```powershell
.\build.ps1 -Mode tests
.\build.ps1 -Mode apk
```

Le contrôle lint est fait par la CI. Pour un build complet local avec réseau :
`.\build.ps1 -Lint -Online`.

## Signature

`app/debug.keystore` est volontairement versionné et sert aussi à signer la
release, afin que les mises à jour s'installent par-dessus les versions
précédentes. Ne pas le remplacer sans prévenir : cela casserait les mises à
jour existantes.

## Tests

Toute logique pure (regroupement des adresses, recherche, pagination, nommage,
dates) doit rester testable en JVM et couverte dans `app/src/test`. Un
changement de mise en page PDF se vérifie par relecture du code, faute
d'appareil ou d'émulateur sur la machine de développement.

## Données personnelles

Ne pas versionner de captures d'écran de conversations réelles, d'export PDF ni
de sauvegarde SMS. Les tests utilisent des numéros et des textes fictifs.

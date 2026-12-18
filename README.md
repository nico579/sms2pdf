# SMS → PDF

Application Android personnelle qui lit l'historique SMS et MMS d'un contact et
le convertit en PDF paginé. Interface en français ; les messages restent sur
l'appareil et l'application n'accède à Internet que pour chercher ses mises à
jour.

**[Télécharger la dernière version](https://github.com/nico579/sms2pdf/releases/latest)**
(APK signé, Android 8.0 ou plus récent).

## Utilisation

1. Installer `SMS2PDF-v1.6.0.apk` (voir [Installation](#installation)).
2. Au premier lancement, autoriser l'accès aux **SMS et MMS** ; l'accès aux
   **contacts** est facultatif et sert seulement à afficher les noms au lieu des
   numéros.
3. Choisir une conversation dans la liste, ou la retrouver avec la recherche
   (nom, début de numéro ou extrait de message ; les accents et la ponctuation
   sont ignorés). La liste est triée par nombre de messages décroissant par
   défaut ; le bouton **Trier** de la barre d'outils propose aussi le dernier
   message le plus récent ou le nom de A à Z, et le choix est mémorisé.
4. Appuyer sur **Exporter en PDF**. Une option permet d'**inclure les photos des
   MMS** ; le choix est mémorisé. La case **Limiter à une plage de dates** (décochée
   par défaut : tous les messages sont exportés) ouvre deux sélecteurs de date,
   du premier au dernier message ; seuls les messages compris entre ces deux
   jours sont alors exportés. Le fichier est enregistré dans
   `Téléchargements/SMS2PDF/` et peut être ouvert ou partagé depuis le dialogue
   qui s'affiche.

Le PDF contient un en-tête avec le contact, le nombre de messages reçus et
envoyés, la période couverte, puis les messages sous forme de bulles avec
séparateurs de jour et numéros de page. Le nom du fichier suit le modèle
`SMS_<contact>_<AAAAMMJJ_HHMM>.pdf`.

Les conversations qui utilisent plusieurs écritures d'un même numéro
(`+33 6 12 34 56 78`, `0612345678`, `06 12 34 56 78`) sont réunies : le zéro
initial et l'indicatif français sont retirés pour la clé de regroupement, sans
confondre les numéros courts ni deux abonnés étrangers distincts.

Les **MMS** sont lus comme les SMS : leur texte apparaît dans le fil et dans le
PDF, et leurs pièces jointes sont signalées par une mention (`1 photo`,
`3 photos`, `2 pièces jointes`). L'option **Inclure les photos des MMS** ajoute
les images au PDF, réduites à 600 pixels et insérées après le message ; les
vidéos et les autres fichiers ne sont jamais extraits. Un fil très illustré
produit un PDF plus lourd et un export plus long.

## Archiver et restaurer

Le menu de la barre d'outils propose **Exporter l'archive**. Le fichier ZIP
contient `messages.csv` (tous les SMS et MMS, un par ligne, texte compris) et un
mode d'emploi. Une archive de 3 000 messages pèse environ 130 Ko et reste
lisible sans l'application.

La case **Inclure les photos des MMS**, proposée avant l'export et mémorisée,
copie en plus les images d'origine dans un dossier `photos` du ZIP ; la dernière
colonne du CSV donne leur nom de fichier. Rien n'est réduit : une archive
illustrée peut peser plusieurs centaines de mégaoctets et l'export prend alors
plusieurs minutes. Les vidéos et les autres fichiers ne sont jamais copiés.

**Importer une archive** compare son contenu aux messages déjà présents
(correspondant, date, sens et texte, quelle que soit l'écriture du numéro), puis
propose de restaurer les SMS manquants. Android n'autorise l'écriture dans la
base des SMS qu'à l'application de messagerie par défaut : SMS → PDF demande
donc ce rôle le temps de l'opération, puis invite à le rendre à l'application
habituelle depuis les réglages des applications par défaut. Pendant ces quelques
secondes, les SMS reçus sont enregistrés par l'application ; les MMS reçus ne
peuvent pas l'être.

Seuls les **SMS** sont réinsérés. Les **MMS** sont exportés (texte et nombre de
pièces jointes) et comptés à l'import, mais ne sont pas restaurés : réécrire un
MMS exige de reconstruire son PDU binaire et ses parties, hors périmètre. Les
photos de l'archive restent donc une sauvegarde consultable, pas un élément
réimportable. Les archives créées avant la version 1.4.1 (format 1, sans colonne
`files`) restent lisibles.

## Installation

L'APK n'est pas distribué sur le Play Store. Depuis un navigateur ou un
gestionnaire de fichiers Android :

1. Autoriser l'installation depuis cette source si Android le demande.
2. Ouvrir `SMS2PDF-v1.6.0.apk` et confirmer.
3. Si une version précédente est installée, elle est mise à jour sans perte de
   données tant que l'APK est signé avec la même clé (celle du dépôt).

Les mises à jour se font en installant le nouvel APK par-dessus l'ancien.
L'application les propose elle-même : au lancement, silencieusement, ou par
l'entrée **Vérifier les mises à jour** du menu. Elle interroge la dernière
release GitHub, télécharge l'APK `SMS2PDF-v…apk` en HTTPS, contrôle sa taille,
son empreinte SHA-256, son paquet, sa version et sa signature, puis ouvre
l'installateur d'Android. La première fois, Android demande d'autoriser
SMS → PDF à installer des applications.

## Permissions et vie privée

| Permission | Raison |
| --- | --- |
| `READ_SMS` | Lire l'historique des SMS et MMS. Obligatoire. |
| `READ_CONTACTS` | Afficher les noms associés aux numéros. Facultatif. |
| `WRITE_EXTERNAL_STORAGE` | Enregistrer dans Téléchargements, uniquement jusqu'à Android 9. |
| `WRITE_SMS`, `SEND_SMS`, `RECEIVE_SMS`, `RECEIVE_MMS`, `RECEIVE_WAP_PUSH` | Rôle d'application SMS par défaut, demandé uniquement pour restaurer une archive ; Android les accorde avec ce rôle, le temps de l'opération. |
| `INTERNET` | Vérifier les mises à jour sur GitHub et télécharger l'APK. Aucun message, contact, PDF ou archive n'est envoyé. |
| `REQUEST_INSTALL_PACKAGES` | Ouvrir l'installateur d'Android pour l'APK de mise à jour téléchargé. |

L'application n'accède à Internet que pour chercher ses mises à jour, en HTTPS
uniquement, sur `api.github.com`, `github.com` et leurs serveurs de
téléchargement (`release-assets.githubusercontent.com`,
`objects.githubusercontent.com`). Les messages, contacts, PDF et archives ne
quittent jamais l'appareil ; il n'y a ni compte, ni statistique, ni publicité.
Les PDF sont écrits localement, et le partage passe par un `FileProvider` qui
n'expose que le fichier choisi.

## Limites connues

- Les **SMS et MMS** sont lus ; les conversations **RCS** (chat) ne le sont pas.
- Les photos des MMS ne sont incluses dans le PDF que si l'option le demande ;
  les vidéos et autres fichiers ne sont jamais extraits. Le PDF indique toujours
  le nombre de pièces jointes. Un MMS de groupe sans SMS est rattaché au premier
  participant (l'expéditeur pour un message reçu, le premier destinataire pour
  un envoyé).
- Certains fabricants restreignent l'accès aux SMS ou demandent une autorisation
  supplémentaire dans leurs réglages propriétaires.
- Android réserve `READ_SMS` aux applications de messagerie par défaut : cette
  application est donc prévue pour un usage personnel, hors Play Store.
- La boîte d'envoi et les messages en échec sont comptés comme envoyés ; les
  brouillons sont ignorés.
- La restauration ne réinsère que les **SMS** ; les MMS ne sont pas récupérés.
  Le rôle d'application SMS par défaut n'est détenu que pendant l'opération,
  mais un MMS reçu dans cet intervalle peut être perdu.
- Un message très long est tronqué dans le PDF au-delà de 32 lignes.

## Construction

Prérequis : JDK 17 ou 21 et le SDK Android (plateforme 37, build-tools 36).
Gradle 9.8.0 est fourni par le wrapper.

```powershell
# Tests unitaires puis APK release, hors ligne
.\build.ps1

# Uniquement les tests
.\build.ps1 -Mode tests

# Uniquement l'APK
.\build.ps1 -Mode apk

# Contrôle lint (nécessite le moteur lint dans le cache ou une connexion)
.\build.ps1 -Lint -Online
```

Sortie : `app/build/outputs/apk/release/app-release.apk`. Le script accepte
aussi `gradlew.bat` directement :

```powershell
.\gradlew.bat --offline testDebugUnitTest assembleRelease
```

La release est minifiée et signée avec `app/debug.keystore`, la clé de
développement versionnée dans le dépôt (mot de passe et alias standard
`android`). Cela permet des installations successives par-dessus l'ancienne
version ; ce n'est pas une clé de publication Play Store.

Le contrôle lint complet est exécuté par le workflow GitHub
(`.github/workflows/release.yml`) : le cache Gradle de la machine de
développement ne contient que le moteur lint 32.0.1, alors que l'AGP utilisé
réclame 32.5.1.

## Tests

115 tests JVM (dont seize Robolectric) couvrent les parties indépendantes
d'Android : regroupement des numéros, indexation et recherche des conversations
(accents et ponctuation ignorés), tri de la liste, interprétation des MMS (dates
en secondes, parties texte, pièces jointes, adresses), mise à l'échelle des
photos, reconnaissance des formats d'image, nommage des fichiers, plage de dates
d'export, format d'archive (échappement CSV, ZIP, colonne des photos, refus des
fichiers étrangers), dédoublonnage avant restauration, statistiques, pagination
du PDF, formats de dates français et logique de mise à jour (versions, release
GitHub, empreintes SHA-256, hôtes autorisés).

Deux tests Robolectric ouvrent réellement `MainActivity` et
`ConversationActivity` : ils exercent le thème, les ressources, la mise en page
et l'initialisation d'AppCompat, et attrapent les incompatibilités de
dépendances qui ne se voient pas à la compilation (un `NoSuchMethodError` au
démarrage a été trouvé de cette façon). Les quatorze autres tests Robolectric
valident l'interprétation des réponses JSON de GitHub sans réseau.

```powershell
.\build.ps1 -Mode tests
```

## Structure

```
app/src/main/java/com/nico/sms2pdf/
  MainActivity.java            liste des conversations, recherche, tri, permissions
  ConversationActivity.java    fil de messages et export
  data/                        modèle, accès SMS et MMS, annuaire, regroupement, tri
  pdf/                         génération A4, pagination, nommage, stockage
  backup/                      archive ZIP, dédoublonnage et restauration des SMS
  update/                      mise à jour depuis les releases GitHub (contrôle, signature)
  ui/                          adaptateurs RecyclerView et couleurs d'avatar
  util/                        dates françaises
```

## Licence

GPL-3.0, voir [LICENSE](LICENSE).

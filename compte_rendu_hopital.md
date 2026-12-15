> **Mise à jour décembre 2026** : le démarrage, l'espace administrateur, la courbe patient et les alertes (avec pouls) ont changé. Voir `LISEZMOI.md` ; les sections 3 (FenetrePrincipale, HttpBridge) et 7 (démarrage) ci-dessous sont partiellement dépassées.

# Compte rendu — Application Hôpital réparti

## 1. Objet du projet

Le projet est un prototype de suivi hospitalier. Il rassemble des comptes (patient, médecin, administrateur), des dossiers patients, des mesures de température et de fréquence cardiaque, des alertes, des rendez-vous et des chambres opératoires.

Il y a **deux interfaces distinctes** :

1. **`hopital-reparti`** : application JavaFX/Swing, qui utilise MySQL/MariaDB et le service RMI Java.
2. **`hopital-web`** : application React séparée, avec des données d'exemple gérées dans le navigateur. Elle n'est pas encore un client complet du backend Java.

Le mot « réparti » désigne ici les composants qui communiquent par des services réseau : RMI pour les opérations de l'application Java, TCP pour les mesures de capteurs et JMS pour diffuser les alertes.

## 2. Principe et architecture Java

```text
JavaFX — connexion / création de compte
                 │ RMI (port 1099)
                 ▼
       HopitalRmiImpl ── HopitalDAO ── MySQL/MariaDB (base hopital)
          ▲        ▲
          │        └── écrans Swing : Patient, Médecin, Admin
          │
CapteurClient ── TCP (port 5000) ── ServeurTCP / ClientHandler
                                          │
                                          ├── écrit mesure/alerte en base
                                          └── publie une alerte JMS (port 61616)

HttpBridgeServer (port 8080) : passerelle HTTP expérimentale pour React
```

Le lancement normal commence par le service RMI. L'écran JavaFX permet ensuite de se connecter ou de créer un compte. Une fois authentifié, `App.java` ouvre l'écran Swing correspondant au rôle.

## 3. Fichiers Java — rôle de chacun

### Démarrage et interfaces

- [`App.java`](./src/main/java/hopital/App.java) — point d'entrée JavaFX (`main`). Affiche la connexion, puis dirige l'utilisateur vers l'interface Patient, Médecin ou Admin selon son rôle. La fermeture de l'espace retourne à la connexion.
- [`FenetreConnexion.java`](./src/main/java/hopital/ui/FenetreConnexion.java) — écrans de connexion et d'inscription. Pour un patient, propose un dossier disponible; pour Médecin/Admin, demande un code d'inscription. Appelle le service RMI sans bloquer le fil graphique.
- [`InterfacePatient.java`](./src/main/java/hopital/ui/InterfacePatient.java) — espace du patient : dossier, constantes et historique, courbe de température, calendrier et créneaux réservables, liste des rendez-vous et annulation par le patient propriétaire du dossier.
- [`InterfaceMedecin.java`](./src/main/java/hopital/ui/InterfaceMedecin.java) — écran médecin : consultation des patients, mesures et alertes; réservation/libération des chambres d'opération et recherche dans les listes de chambres et de patients. En mode Admin, un médecin responsable doit être sélectionné avant une réservation.
- [`InterfaceSystemeHopital.java`](./src/main/java/hopital/ui/InterfaceSystemeHopital.java) — écran de supervision Admin : actualise les informations des patients, filtre les fiches par nom, affiche mesures/alertes, écoute les messages JMS et permet d'ouvrir les espaces Patient et Médecin.
- [`FenetrePrincipale.java`](./src/main/java/hopital/ui/FenetrePrincipale.java) — tableau de bord Swing de suivi général, avec statut MySQL/TCP, mesures, alertes et historique. C'est un écran de supervision historique, distinct du flux de connexion par rôle.

### Accès aux données et échanges RMI

- [`DatabaseConnection.java`](./src/main/java/hopital/db/DatabaseConnection.java) — ouvre une connexion JDBC à partir des propriétés `db.*` de `src/main/resources/config.properties`.
- [`AppConfig.java`](./src/main/java/hopital/config/AppConfig.java) — charge le fichier `config.properties` depuis les ressources et signale explicitement une propriété manquante.
- [`HopitalDAO.java`](./src/main/java/hopital/db/HopitalDAO.java) — requêtes SQL métier : comptes et authentification, dossiers, mesures, alertes, rendez-vous et chambres. Chaque méthode ouvre sa connexion et utilise des `PreparedStatement`; les mots de passe utilisent PBKDF2-HMAC-SHA256 avec sel.
- [`InitialiserBase.java`](./src/main/java/hopital/db/InitialiserBase.java) — vérifie au démarrage du serveur RMI les tables et colonnes attendues; ajoute quatre patients et quatre chambres de démonstration uniquement si les tables correspondantes sont vides, ainsi que les comptes Admin de démonstration manquants sans supprimer les comptes existants.
- [`HopitalRmiService.java`](./src/main/java/hopital/rmi/HopitalRmiService.java) — contrat distant RMI : authentification, création de compte et opérations de consultation/réservation.
- [`HopitalRmiImpl.java`](./src/main/java/hopital/rmi/HopitalRmiImpl.java) — implémente le contrat RMI et délègue les opérations au DAO. Valide les rôles/codes d'inscription et bloque temporairement un identifiant après plusieurs échecs de connexion.
- [`ServeurRMI.java`](./src/main/java/hopital/rmi/ServeurRMI.java) — initialise et affiche le bilan `[DB]`, puis démarre le registre RMI sur le port `1099` et publie le service sous le nom `HopitalService`.

### Mesures et alertes distribuées

- [`ServeurTCP.java`](./src/main/java/hopital/tcp/ServeurTCP.java) — écoute les clients de capteurs sur le port `5000` et confie chaque connexion à un gestionnaire séparé.
- [`ClientHandler.java`](./src/main/java/hopital/tcp/ClientHandler.java) — lit une ligne `patientId;temperature;frequence`, l'enregistre et, si les valeurs dépassent les seuils critiques codés, écrit une alerte et tente de la publier par JMS. Un délai anti-doublon est appliqué par patient.
- [`CapteurClient.java`](./src/main/java/hopital/tcp/CapteurClient.java) — simule un ou plusieurs capteurs; sans argument, lance trois flux d'exemple pour les patients 1, 2 et 3. L'option `--alerte <patientId>` envoie une mesure critique unique.
- [`AlerteJmsProducer.java`](./src/main/java/hopital/jms/AlerteJmsProducer.java) — envoie les alertes sur le topic ActiveMQ `hopital.alertes.critiques` (`tcp://localhost:61616`). La sauvegarde en base reste le mécanisme principal si le broker est absent.
- [`AlerteJmsConsumer.java`](./src/main/java/hopital/jms/AlerteJmsConsumer.java) — écoute ce topic et transmet les messages reçus à l'écran qui s'y abonne.

### Passerelle HTTP

- [`HttpBridgeServer.java`](./src/main/java/hopital/http/HttpBridgeServer.java) — passerelle expérimentale, non lancée par l'application. La route `/api/etat` est un contrôle de disponibilité; les routes POST d'écriture répondent HTTP 501 et ne prétendent pas enregistrer les données.

### Modèles échangés entre les composants

- [`Utilisateur.java`](./src/main/java/hopital/model/Utilisateur.java) — identité, nom, rôle et identifiant de dossier patient lié.
- [`Patient.java`](./src/main/java/hopital/model/Patient.java) — dossier d'un patient : identifiant, nom, âge, service et chambre.
- [`Mesure.java`](./src/main/java/hopital/model/Mesure.java) — mesure vitale horodatée : température et fréquence cardiaque.
- [`Alerte.java`](./src/main/java/hopital/model/Alerte.java) — alerte associée à un patient, avec date et message.
- [`RendezVous.java`](./src/main/java/hopital/model/RendezVous.java) — rendez-vous : patient, date/heure, motif et médecin.
- [`ChambreOperation.java`](./src/main/java/hopital/model/ChambreOperation.java) — chambre opératoire : code, spécialité, disponibilité et médecin réservant.

## 4. Base de données et configuration

- [`schema.sql`](./schema.sql) décrit la base `hopital` et les tables `utilisateur`, `patient`, `mesure`, `alerte`, `chambre_operation` et `rendez_vous`. Il insère quatre patients et quatre chambres de démonstration.
- [`migration_espace_patient.sql`](./migration_espace_patient.sql) est une migration destinée à une base déjà créée : elle ajoute la liaison compte/dossier, les champs service/chambre et le motif du rendez-vous, puis ajoute des contraintes d'unicité.
- [`src/main/resources/config.properties`](./src/main/resources/config.properties) regroupe l'URL JDBC, les identifiants MySQL et les codes d'inscription de démonstration. La valeur de mot de passe XAMPP par défaut est vide.
- [`pom.xml`](./pom.xml) configure Maven, Java 17, JavaFX et les dépendances ActiveMQ et MySQL Connector/J.
- [`.gitignore`](./.gitignore) exclut notamment les classes compilées, `target/` et les réglages locaux VS Code.

La migration n'est **pas exécutée automatiquement** par l'application. Elle augmente notamment la taille de `utilisateur.sel` pour stocker le format PBKDF2. Avant de l'utiliser sur une base existante dans XAMPP/phpMyAdmin, faire une sauvegarde et vérifier les tables/contraintes présentes : les index uniques ne doivent pas exister en double et aucune donnée ne doit violer l'unicité. Ne pas supprimer la base pour appliquer cette évolution.

## 5. Frontend React (`hopital-web`)

- [`src/App.js`](../hopital-web/src/App.js) — interface web à écrans Patient, Médecin et Système/Admin. Contient des comptes et des données de démonstration codés dans le fichier, des formulaires, des créneaux, des chambres, une simulation de mesures et des alertes. L'état est gardé dans les composants React; un rechargement de page le réinitialise.
- [`src/index.js`](../hopital-web/src/index.js) — monte le composant principal dans la page.
- [`src/index.css`](../hopital-web/src/index.css) — importe Tailwind et définit les styles de base.
- [`src/App.test.js`](../hopital-web/src/App.test.js) — test Create React App d'origine qui cherche encore le lien « learn react »; il ne représente pas encore un test adapté à l'interface actuelle.
- [`src/setupTests.js`](../hopital-web/src/setupTests.js) — charge les extensions d'assertion de Testing Library.
- [`src/reportWebVitals.js`](../hopital-web/src/reportWebVitals.js) — utilitaire optionnel de mesure de performance du navigateur.
- [`src/logo.svg`](../hopital-web/src/logo.svg) — logo Create React App d'origine.
- [`package.json`](../hopital-web/package.json) et [`package-lock.json`](../hopital-web/package-lock.json) — scripts et versions des dépendances npm.
- [`tailwind.config.js`](../hopital-web/tailwind.config.js) et [`postcss.config.js`](../hopital-web/postcss.config.js) — configuration Tailwind/PostCSS.
- [`public/index.html`](../hopital-web/public/index.html), `public/favicon.ico`, `public/logo192.png`, `public/logo512.png`, `public/manifest.json`, `public/robots.txt` — page HTML d'entrée et ressources statiques héritées de Create React App.
- [`README.md`](../hopital-web/README.md) — aide Create React App générique; elle ne documente pas encore les particularités de l'application hospitalière.
- [`.gitignore`](../hopital-web/.gitignore) — exclut `node_modules`, le build et certains fichiers locaux.

Les comptes web de démonstration définis dans `App.js` sont `amira`, `youssef`, `drcamile` et `admin`, avec le mot de passe de démonstration `123`. **Ce ne sont pas les comptes de la base Java.** Le frontend propose un mode démo et un mode backend, mais la passerelle HTTP actuelle ne fait pas persister les réservations. Les mesures simulées par React restent également locales et ne traversent pas le serveur TCP.

`node_modules/` et `build/` sont des dossiers générés par npm; ils ne sont pas des sources à modifier manuellement.

## 6. Données et fonctions principales

### Patient

Le compte Patient est lié à un dossier existant. L'écran Java lit ce dossier et ses mesures, affiche la courbe, propose un calendrier et empêche de sélectionner un créneau déjà pris. Le patient peut consulter les rendez-vous et demander l'annulation de ceux associés à son dossier.

### Médecin

Le médecin peut consulter les dossiers et les alertes/mesures, ainsi que réserver ou libérer une chambre opératoire. Les réservations sont partagées via RMI et enregistrées en base.

### Administrateur

L'Admin supervise les patients et les alertes. L'écran peut écouter les alertes JMS si ActiveMQ est en marche et ouvrir l'espace Patient.

### Capteurs

Le simulateur envoie périodiquement des mesures au serveur TCP. Les mesures et alertes persistées sont consultables par les écrans Java. Les seuils de génération des alertes TCP sont définis dans `ClientHandler`; ceux utilisés par la démonstration React sont distincts et ne doivent pas être considérés comme une règle médicale.

## 7. Démarrage et essais locaux

### Prérequis

- Java 17 et Maven;
- XAMPP avec MySQL/MariaDB démarré;
- base `hopital` et schéma compatible avec les colonnes attendues par le code;
- ActiveMQ uniquement pour tester la diffusion JMS;
- Node.js/npm uniquement pour l'interface React.

### Application Java

1. Démarrer MySQL depuis le panneau XAMPP et vérifier que la base `hopital` est accessible.
2. Dans VS Code, lancer la classe `hopital.rmi.ServeurRMI` (le serveur vérifie/répare le schéma, crée les comptes Admin de démonstration manquants sans vider la base, puis affiche le bilan `[DB]`; le serveur doit rester démarré).
3. Depuis `hopital-reparti`, démarrer l'interface avec `mvn javafx:run`.
4. Pour se connecter en Admin, utiliser un identifiant `admin01` à `admin14` et le mot de passe `hopital2026`. On peut aussi créer un compte. La création d'un compte Médecin/Admin nécessite respectivement le code d'inscription `MED2026` ou `ADMIN2026`; ce sont des codes de démonstration codés dans le serveur.
5. Pour tester les mesures, démarrer séparément `ServeurTCP`, puis lancer `CapteurClient`. Pour provoquer une alerte sans attendre, lancer `CapteurClient --alerte 1` (ou remplacer `1` par l'identifiant patient). ActiveMQ doit être démarré pour observer les alertes JMS en direct; sinon, l'alerte peut tout de même être sauvegardée en base.

### Interface React

Depuis `hopital-web`, exécuter `npm start`, puis ouvrir `http://localhost:3000`. Tester avec les identifiants de démonstration décrits plus haut. Une réservation effectuée dans cette démo confirme d'abord un changement d'état local; ne pas en conclure que la ligne a été enregistrée dans MySQL.

### Vérifications déjà réalisées

Selon les validations effectuées pendant le développement, `mvn clean test` a compilé le projet Java avec succès; aucun test automatisé Java n'était présent. Le build React avait également réussi. Le test React `App.test.js` reste toutefois le test Create React App par défaut et peut ne plus correspondre à l'écran.

## 8. Points importants et limites

1. **Deux applications, deux états distincts :** l'écran React n'est pas l'écran Java et les comptes de démo React ne sont pas des utilisateurs MySQL.
2. **La passerelle HTTP est incomplète :** ses endpoints de réservation répondent actuellement succès sans persister les demandes. N'utiliser que le parcours Java/RMI pour tester les réservations enregistrées.
3. **La configuration DB est locale et codée en dur :** `root` sans mot de passe convient éventuellement à un XAMPP de développement isolé, jamais à un déploiement.
4. **Données patient :** les valeurs de service et chambre ajoutées comme placeholders (« Non renseigné », « Chambre à préciser ») doivent être remplacées par de vraies données de test adaptées.
5. **Migration :** sauvegarder la base et contrôler les index avant exécution; la migration n'a pas été appliquée automatiquement. Les comptes existants au format SHA-256 avec sel sont migrés vers PBKDF2 lors de leur prochaine connexion réussie.
6. **Codes d'inscription et santé :** les codes Médecin/Admin sont dans le code source et les seuils sont des règles de démonstration. Ce prototype n'est pas un dispositif médical ni un système prêt pour des données réelles.
7. **Démarrage des services :** MySQL doit être opérationnel avant l'accès aux données; le registre RMI doit être lancé avant la connexion; TCP et ActiveMQ ne sont nécessaires que pour tester les flux correspondants.


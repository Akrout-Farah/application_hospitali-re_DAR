# Smart Hospital — mode d'emploi

## Lancer l'application (un seul clic)

1. Démarrer **MySQL** (XAMPP → *Start* sur MySQL).
2. Dans le dossier du projet : `mvn javafx:run` (ou lancer `hopital.Launcher` depuis VS Code).
3. Se connecter. **Au premier lancement** l'application prépare toute seule la base
   (une dizaine de secondes) : 20 médecins, 50 patients, 14 administrateurs, 20 salles d'opération
   et un historique de mesures pour que les courbes soient déjà dessinées.

Plus besoin de lancer `ServeurRMI`, `ServeurTCP` ou `CapteurClient` à la main : l'application s'en charge.
Ils restent lançables séparément (voir plus bas).

## Comptes de démonstration (mot de passe : `hopital2026`)

| Rôle | Identifiants |
|---|---|
| Administrateur | `admin01` … `admin14` |
| Médecin | `dr_ahmed_ben_salah`, `dr_leila_mansouri`, … (`dr_` + nom en minuscules) |
| Patient | `amira_ben_ali`, `youssef_trabelsi`, … (nom en minuscules) |

## Ce que voit chaque utilisateur

* **Administrateur** — tableau de bord : 6 chiffres clés, *Patients à surveiller* (critique / attention),
  *Dernières alertes* avec **température et pouls (FC)**. Mise à jour automatique toutes les 5 s.
  Double-clic sur un patient = sa fiche (courbes température et pouls, alertes).
* **Médecin** — réservation / libération des salles d'opération, mesures et alertes de chaque patient
  (température, pouls, valeurs anormales en orange / rouge).
* **Patient** — son dossier, sa courbe de température (bouton *Pouls* pour voir le pouls), prise et annulation
  de rendez-vous. Les constantes se rafraîchissent toutes les 10 s.

Aucun écran ne mentionne RMI, TCP ou JMS : les messages d'erreur sont en français simple.

## Seuils (fichier `hopital/model/SeuilsVitaux.java`)

| État | Condition |
|---|---|
| Critique (+ alerte enregistrée) | température > 39,0 °C **ou** pouls > 150 bpm |
| Attention | température ≥ 38,0 °C **ou** pouls ≥ 120 bpm |

Prototype pédagogique : ce n'est pas un dispositif médical.

## Architecture (inchangée côté technique, invisible côté utilisateur)

```
Capteurs simulés ── TCP (port 5000, un thread par mesure) ── ClientHandler ── MySQL
                                                                  └── alerte ── JMS (ActiveMQ, optionnel)
Écrans (Admin / Médecin / Patient) ── RMI (port 1099, HopitalService) ── HopitalDAO ── MySQL
```

* `DemarrageServices` démarre la base, le service RMI, le serveur TCP et le simulateur au lancement.
* `SimulateurCapteurs` envoie les mesures des 50 patients **par TCP** (comme de vrais capteurs).
* Pour tout lancer à la main (démo du fonctionnement réparti) : `ServeurRMI`, puis `ServeurTCP`, puis
  `CapteurClient`, et mettre `simulation.capteurs=false` dans `config.properties`.
* `CapteurClient --alerte <idPatient>` force une alerte critique.
* ActiveMQ est facultatif : sans lui, les alertes sont quand même enregistrées en base et affichées.

## Mise à niveau d'une ancienne base

Rien à faire : au démarrage l'application ajoute les colonnes manquantes (`alerte.temperature`,
`alerte.frequence_cardiaque`), complète les salles à 20 et crée les médecins/patients absents,
**sans rien supprimer**. Les anciennes alertes sont relues pour en extraire température et pouls.
Pour repartir de zéro : lancer `hopital.db.PeuplerBase`.

## Réglages (`src/main/resources/config.properties`)

* `db.*` : accès MySQL — `simulation.capteurs=true|false` — codes d'inscription médecin / admin.

## Utiliser l'application à deux (démo : deux patients en même temps)

* Lancer l'application **deux fois** (deux fenêtres de connexion). Le premier lancement héberge les services
  (base, mesures, capteurs) : **le garder ouvert** jusqu'à la fin. Le deuxième s'y connecte automatiquement.
* Un créneau de rendez-vous est unique pour tout l'hôpital (date + heure) : la base de données refuse
  un deuxième rendez-vous sur le même créneau, même si deux patients valident en même temps.
* Les créneaux pris par un autre patient se verrouillent tout seuls à l'écran en 3 secondes environ.
* `dossiers_demo_video.sql` ajoute 3 dossiers patients sans compte pour montrer la création de compte.

## Nouveautés de la version 4

* La création de compte : le message « Aucun dossier patient disponible » ne s'affiche plus sur l'écran de
  connexion, seulement dans l'onglet « Créer un compte ».
* L'espace patient s'adapte aux petites fenêtres (deux fenêtres côte à côte sur un écran de 1600 px) et le
  formulaire de rendez-vous est plus large.
* Dans le champ « Motif de consultation », la touche Entrée valide le rendez-vous.
* Les dossiers ajoutés après le démarrage reçoivent leurs mesures en moins d'une minute.

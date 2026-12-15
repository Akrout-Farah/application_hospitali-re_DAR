CREATE DATABASE IF NOT EXISTS hopital CHARACTER SET utf8mb4;
USE hopital;

CREATE TABLE IF NOT EXISTS utilisateur (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    nom_complet VARCHAR(100) NOT NULL,
    sel VARCHAR(64) NOT NULL,
    mot_de_passe_hash CHAR(64) NOT NULL,
    role ENUM('PATIENT','MEDECIN','ADMIN') NOT NULL DEFAULT 'PATIENT',
    patient_id INT NULL UNIQUE,
    specialite VARCHAR(60) NULL,
    date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS patient (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nom VARCHAR(100) NOT NULL,
    age INT NOT NULL,
    service VARCHAR(100) NOT NULL DEFAULT 'Non renseigné',
    chambre VARCHAR(100) NOT NULL DEFAULT 'Chambre à préciser'
);

CREATE TABLE IF NOT EXISTS mesure (
    id INT AUTO_INCREMENT PRIMARY KEY,
    patient_id INT NOT NULL,
    date_mesure TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    temperature DOUBLE NOT NULL,
    frequence_cardiaque INT NOT NULL,
    FOREIGN KEY (patient_id) REFERENCES patient(id)
);

CREATE TABLE IF NOT EXISTS alerte (
    id INT AUTO_INCREMENT PRIMARY KEY,
    patient_id INT NOT NULL,
    date_alerte TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    message VARCHAR(255) NOT NULL,
    temperature DOUBLE NULL,
    frequence_cardiaque INT NULL,
    FOREIGN KEY (patient_id) REFERENCES patient(id)
);

CREATE TABLE IF NOT EXISTS chambre_operation (
    id INT AUTO_INCREMENT PRIMARY KEY,
    code_chambre VARCHAR(30) NOT NULL UNIQUE,
    specialite VARCHAR(100) NOT NULL,
    disponible BOOLEAN NOT NULL DEFAULT TRUE,
    reservee_par VARCHAR(100)
);

CREATE TABLE IF NOT EXISTS rendez_vous (
    id INT AUTO_INCREMENT PRIMARY KEY,
    patient_id INT NOT NULL,
    date_rdv DATE NOT NULL,
    heure_rdv TIME NOT NULL,
    medecin VARCHAR(100) NOT NULL,
    motif VARCHAR(255) NOT NULL DEFAULT 'Consultation',
    UNIQUE KEY uq_rendez_vous_creneau (date_rdv, heure_rdv),
    FOREIGN KEY (patient_id) REFERENCES patient(id)
);

-- Les médecins, les 50 patients (avec leur compte) et les 20 salles d'opération sont créés
-- automatiquement par l'application au premier lancement (voir InitialiserBase / PeuplerBase).

INSERT IGNORE INTO chambre_operation (code_chambre, specialite, disponible) VALUES
('SALLE-A1', 'Cardiologie', TRUE),
('SALLE-A2', 'Soins Intensifs', TRUE),
('SALLE-B1', 'Pédiatrie', TRUE),
('SALLE-B2', 'Chirurgie', TRUE);
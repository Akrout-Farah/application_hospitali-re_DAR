-- Trois dossiers patients SANS compte, pour montrer la création de compte dans la vidéo.
-- À exécuter AVANT de lancer l'application (ainsi les courbes des nouveaux patients sont déjà remplies).
USE hopital;
INSERT INTO patient (nom, age, service, chambre) VALUES
('Lina Ben Salem', 34, 'Cardiologie', 'Chambre 151'),
('Mehdi Karray', 41, 'Neurologie', 'Chambre 152'),
('Yasmine Trabelsi', 29, 'Pneumologie', 'Chambre 153');

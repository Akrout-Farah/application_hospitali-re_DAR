USE hopital;

ALTER TABLE utilisateur
    MODIFY COLUMN sel VARCHAR(64) NOT NULL;

ALTER TABLE utilisateur
    ADD COLUMN IF NOT EXISTS patient_id INT NULL;

ALTER TABLE patient
    ADD COLUMN IF NOT EXISTS service VARCHAR(100) NOT NULL DEFAULT 'Non renseigné',
    ADD COLUMN IF NOT EXISTS chambre VARCHAR(100) NOT NULL DEFAULT 'Chambre à préciser';

ALTER TABLE rendez_vous
    ADD COLUMN IF NOT EXISTS motif VARCHAR(255) NOT NULL DEFAULT 'Consultation';

CREATE UNIQUE INDEX uq_utilisateur_patient_id ON utilisateur (patient_id);
CREATE UNIQUE INDEX uq_rendez_vous_creneau ON rendez_vous (date_rdv, heure_rdv);

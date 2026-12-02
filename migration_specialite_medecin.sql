USE hopital;

ALTER TABLE utilisateur
    ADD COLUMN IF NOT EXISTS specialite VARCHAR(60) NULL;

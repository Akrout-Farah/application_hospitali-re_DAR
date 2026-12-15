package hopital;

import hopital.config.AppConfig;
import hopital.db.InitialiserBase;
import hopital.rmi.ServeurRMI;
import hopital.tcp.ServeurTCP;
import hopital.tcp.SimulateurCapteurs;

/**
 * Prépare tout ce qui tourne « derrière » les écrans : base de données, service central,
 * réception des mesures des capteurs et simulation des capteurs.
 * L'utilisateur n'a rien à lancer à part : il ouvre l'application, c'est tout.
 *
 * (Chaque élément peut toujours être lancé séparément : ServeurRMI, ServeurTCP, CapteurClient.)
 */
public final class DemarrageServices {

    private static boolean demarre;

    private DemarrageServices() {
    }

    public static synchronized void demarrer() throws Exception {
        if (demarre) return;
        InitialiserBase.initialiser();
        ServeurRMI.demarrerSiAbsent();
        // Si l'application est ouverte une 2e fois (ou si le serveur de mesures est lancé à part),
        // c'est l'autre lancement qui s'en occupe : on ne double ni le serveur ni les capteurs.
        boolean serveurMesuresLocal = ServeurTCP.demarrerEnArrierePlan();
        if (serveurMesuresLocal
                && Boolean.parseBoolean(AppConfig.lireOuDefaut("simulation.capteurs", "true"))) {
            SimulateurCapteurs.demarrerEnArrierePlan();
        }
        demarre = true;
    }
}

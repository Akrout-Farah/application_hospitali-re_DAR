package hopital.rmi;

import hopital.db.InitialiserBase;

import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class ServeurRMI {
    public static final int PORT_RMI = 1099;
    public static final String NOM_SERVICE = "HopitalService";

    // Références conservées pour que le service ne soit jamais ramassé par le garbage collector.
    private static Registry registre;
    private static HopitalRmiImpl service;

    /**
     * Démarre le registre et publie le service, sauf s'il tourne déjà
     * (par exemple lancé à part avec « ServeurRMI »). Renvoie true si on l'a démarré ici.
     */
    public static synchronized boolean demarrerSiAbsent() throws RemoteException {
        try {
            LocateRegistry.getRegistry("localhost", PORT_RMI).lookup(NOM_SERVICE);
            System.out.println("[RMI] Service déjà actif sur le port " + PORT_RMI + " : réutilisé.");
            return false;
        } catch (NotBoundException | RemoteException ignore) {
            // pas de service : on le démarre
        }
        System.setProperty("java.rmi.server.hostname", "localhost");
        registre = LocateRegistry.createRegistry(PORT_RMI);
        service = new HopitalRmiImpl();
        registre.rebind(NOM_SERVICE, service);
        System.out.println("[RMI] Serveur prêt sur le port " + PORT_RMI);
        return true;
    }

    public static void main(String[] args) throws Exception {
        try {
            InitialiserBase.initialiser();
        } catch (Exception e) {
            System.err.println("[DB] Échec de l'initialisation : " + e.getMessage());
            throw e;
        }
        demarrerSiAbsent();
    }
}

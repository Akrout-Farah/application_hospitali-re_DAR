package hopital.rmi;

import hopital.db.InitialiserBase;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class ServeurRMI {
    public static final int PORT_RMI = 1099;
    public static final String NOM_SERVICE = "HopitalService";

    public static void main(String[] args) throws Exception {
        try {
            InitialiserBase.initialiser();
        } catch (Exception e) {
            System.err.println("[DB] Échec de l'initialisation : " + e.getMessage());
            throw e;
        }
        Registry registre = LocateRegistry.createRegistry(PORT_RMI);
        registre.rebind(NOM_SERVICE, new HopitalRmiImpl());
        System.out.println("[RMI] Serveur prêt sur le port " + PORT_RMI);
    }
}
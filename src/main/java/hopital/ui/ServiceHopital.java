package hopital.ui;

import hopital.rmi.HopitalRmiService;
import hopital.rmi.ServeurRMI;

import java.rmi.registry.LocateRegistry;
import java.sql.SQLException;
import java.util.concurrent.ExecutionException;

/**
 * Point d'accès unique des écrans au service de l'hôpital.
 * Les écrans n'ont pas à connaître la technique utilisée derrière :
 * les erreurs sont traduites en phrases simples.
 */
public final class ServiceHopital {

    public static final String MESSAGE_INDISPONIBLE =
            "Le système de l'hôpital ne répond pas pour le moment. Réessayez dans un instant.";

    private static volatile HopitalRmiService service;

    private ServiceHopital() {
    }

    public static HopitalRmiService obtenir() throws Exception {
        HopitalRmiService courant = service;
        if (courant == null) {
            synchronized (ServiceHopital.class) {
                if (service == null) {
                    service = (HopitalRmiService) LocateRegistry
                            .getRegistry("localhost", ServeurRMI.PORT_RMI)
                            .lookup(ServeurRMI.NOM_SERVICE);
                }
                courant = service;
            }
        }
        return courant;
    }

    /** À appeler après un échec : la prochaine demande rétablira la liaison. */
    public static void oublier() {
        service = null;
    }

    /** Traduit n'importe quelle erreur technique en une phrase compréhensible par tous. */
    public static String messageClair(Throwable erreur) {
        Throwable cause = erreur;
        while ((cause instanceof ExecutionException || cause instanceof java.lang.reflect.InvocationTargetException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        Throwable racine = cause;
        while (racine.getCause() != null && racine.getCause() != racine) {
            racine = racine.getCause();
        }
        System.err.println("[Détail technique] " + racine);
        if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException) {
            return cause.getMessage();
        }
        if (racine instanceof SQLException) {
            return "Les données de l'hôpital sont momentanément inaccessibles. Réessayez dans un instant.";
        }
        return MESSAGE_INDISPONIBLE;
    }
}

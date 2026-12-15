package hopital.jms;

import javax.jms.Connection;
import javax.jms.ConnectionFactory;
import javax.jms.DeliveryMode;
import javax.jms.Destination;
import javax.jms.JMSException;
import javax.jms.MessageProducer;
import javax.jms.Session;
import javax.jms.TextMessage;
import java.lang.reflect.Constructor;

public class AlerteJmsProducer {
    public static final String BROKER_URL = "tcp://localhost:61616";
    public static final String TOPIC_ALERTES = "hopital.alertes.critiques";

    private ConnectionFactory creerConnectionFactory() throws Exception {
        // Chargement dynamique d'ActiveMQConnectionFactory pour compiler même sans dépendance ActiveMQ chargée
        Class<?> clazz = Class.forName("org.apache.activemq.ActiveMQConnectionFactory");
        Constructor<?> ctor = clazz.getConstructor(String.class);
        return (ConnectionFactory) ctor.newInstance(BROKER_URL);
    }

    public boolean publierAlerte(int patientId, double temperature, int frequenceCardiaque, String message) {
        Connection connection = null;
        Session session = null;
        try {
            ConnectionFactory factory = creerConnectionFactory();
            connection = factory.createConnection();
            connection.start();

            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            Destination topic = session.createTopic(TOPIC_ALERTES);

            MessageProducer producer = session.createProducer(topic);
            producer.setDeliveryMode(DeliveryMode.NON_PERSISTENT);

            String payload = patientId + "|" + temperature + "|" + frequenceCardiaque + "|" + message;
            TextMessage textMessage = session.createTextMessage(payload);
            textMessage.setIntProperty("patientId", patientId);
            textMessage.setDoubleProperty("temperature", temperature);
            textMessage.setIntProperty("frequenceCardiaque", frequenceCardiaque);

            producer.send(textMessage);
            System.out.println("[JMS-Producer] Alerte publiée sur le topic '" + TOPIC_ALERTES + "' -> " + payload);
            return true;

        } catch (ClassNotFoundException e) {
            System.out.println("[JMS-Producer] Classe ActiveMQ non trouvée dans le classpath (alerte gardée en BD).");
            return false;
        } catch (JMSException e) {
            System.out.println("[JMS-Producer] Broker JMS indisponible (" + e.getMessage() + ") - alerte gardée en BD.");
            return false;
        } catch (Exception e) {
            System.out.println("[JMS-Producer] Publication JMS ignorée (" + e.getMessage() + ") - alerte gardée en BD.");
            return false;
        } finally {
            fermerProprement(session, connection);
        }
    }

    public static void notifierAlerteSiDisponible(int patientId, double temperature, int frequenceCardiaque, String message) {
        try {
            AlerteJmsProducer producer = new AlerteJmsProducer();
            producer.publierAlerte(patientId, temperature, frequenceCardiaque, message);
        } catch (Exception ignored) {
            // Sécurité supplémentaire : ne jamais bloquer le thread TCP
        }
    }

    private void fermerProprement(Session session, Connection connection) {
        if (session != null) {
            try {
                session.close();
            } catch (JMSException ignored) {
            }
        }
        if (connection != null) {
            try {
                connection.close();
            } catch (JMSException ignored) {
            }
        }
    }
}
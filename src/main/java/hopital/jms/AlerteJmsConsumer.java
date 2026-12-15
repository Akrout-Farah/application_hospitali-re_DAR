package hopital.jms;

import javax.jms.Connection;
import javax.jms.ConnectionFactory;
import javax.jms.Destination;
import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.MessageListener;
import javax.jms.Session;
import javax.jms.TextMessage;
import java.lang.reflect.Constructor;
import java.util.function.Consumer;

public class AlerteJmsConsumer {
    public static final String BROKER_URL = "tcp://localhost:61616";
    public static final String TOPIC_ALERTES = "hopital.alertes.critiques";

    private Connection connection;
    private Session session;
    private MessageConsumer consumer;

    public void demarrerEcoute(Consumer<String> onMessageRecu) {
        try {
            Class<?> clazz = Class.forName("org.apache.activemq.ActiveMQConnectionFactory");
            Constructor<?> ctor = clazz.getConstructor(String.class);
            ConnectionFactory factory = (ConnectionFactory) ctor.newInstance(BROKER_URL);

            connection = factory.createConnection();
            connection.start();

            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            Destination topic = session.createTopic(TOPIC_ALERTES);

            consumer = session.createConsumer(topic);
            consumer.setMessageListener(new MessageListener() {
                @Override
                public void onMessage(Message message) {
                    if (message instanceof TextMessage) {
                        try {
                            String texte = ((TextMessage) message).getText();
                            System.out.println("[JMS-Consumer] Reçu sur '" + TOPIC_ALERTES + "' -> " + texte);
                            if (onMessageRecu != null) {
                                onMessageRecu.accept(texte);
                            }
                        } catch (JMSException e) {
                            System.err.println("[JMS-Consumer] Erreur lecture message : " + e.getMessage());
                        }
                    }
                }
            });

            System.out.println("[JMS-Consumer] En écoute asynchrone sur le topic '" + TOPIC_ALERTES + "'...");
        } catch (Exception e) {
            System.out.println("[JMS-Consumer] Broker JMS non actif pour l'instant (" + e.getMessage() + ").");
        }
    }

    public void arreter() {
        if (consumer != null) {
            try {
                consumer.close();
            } catch (JMSException ignored) {
            }
        }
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

    public static void main(String[] args) {
        AlerteJmsConsumer c = new AlerteJmsConsumer();
        c.demarrerEcoute(msg -> System.out.println("-> Callback alerte : " + msg));

        // Maintenir le programme en vie pour écouter les messages
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            c.arreter();
        }
    }
}
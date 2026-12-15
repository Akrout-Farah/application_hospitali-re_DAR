package hopital.db;

import hopital.config.AppConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
                AppConfig.lire("db.url"),
                AppConfig.lire("db.username"),
                AppConfig.lire("db.password"));
    }
}
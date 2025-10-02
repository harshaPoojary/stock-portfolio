import java.sql.Connection;
import java.sql.DriverManager;

public class TestSQLite {
    public static void main(String[] args) {
        try {
            // Load the SQLite JDBC driver explicitly
            Class.forName("org.sqlite.JDBC");

            // Path to your database file
            String url = "jdbc:sqlite:C:/Users/HARSHA/Downloads/sqlite-tools-win-x64-3500400/stock_portfolio.db";
            Connection conn = DriverManager.getConnection(url);

            if (conn != null) {
                System.out.println("✅ Connected to SQLite successfully!");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

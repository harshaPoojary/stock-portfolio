import java.sql.*;
import java.util.Scanner;

public class PortfolioManager {
    private static final String DB_URL = "jdbc:sqlite:C:/Users/HARSHA/Downloads/sqlite-tools-win-x64-3500400/stock_portfolio.db";

    public static void main(String[] args) {
        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            Class.forName("org.sqlite.JDBC");
            System.out.println("✅ Connected to SQLite database!");

            Scanner sc = new Scanner(System.in);
            while (true) {
                System.out.println("\nChoose an option:");
                System.out.println("0. Show All Stocks");
                System.out.println("1. Buy Stock");
                System.out.println("2. Sell Stock");
                System.out.println("3. View Portfolio (with P/L)");
                System.out.println("4. Exit");
                System.out.println("5. Show Transaction History");

                int choice = sc.nextInt();
                sc.nextLine(); // consume newline

                switch (choice) {
                    case 0 -> showAllStocks(conn);
                    case 1 -> buyStock(conn, sc);
                    case 2 -> sellStock(conn, sc);
                    case 3 -> viewPortfolio(conn);
                    case 4 -> {
                        System.out.println("Exiting...");
                        return;
                    }
                    case 5 -> showTransactions(conn);
                    default -> System.out.println("❌ Invalid choice!");
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // --- Show all stocks ---
    private static void showAllStocks(Connection conn) throws SQLException {
        String query = "SELECT stock_id, ticker, name, sector FROM stocks";
        try (Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery(query);
            System.out.println("\n📈 Available Stocks:");
            while (rs.next()) {
                System.out.printf("ID: %d | Ticker: %s | Name: %s | Sector: %s\n",
                        rs.getInt("stock_id"), rs.getString("ticker"),
                        rs.getString("name"), rs.getString("sector"));
            }
        }
    }

    // --- Show transaction history ---
    private static void showTransactions(Connection conn) throws SQLException {
        String query = "SELECT t.transaction_id, s.ticker, t.trans_type, t.quantity, t.price, t.trans_date " +
                       "FROM transactions t JOIN stocks s ON t.stock_id = s.stock_id ORDER BY t.trans_date, t.transaction_id";
        try (Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery(query);
            System.out.println("\n📝 Transaction History:");
            while (rs.next()) {
                System.out.printf("ID: %d | Stock: %s | Type: %s | Qty: %d | Price: %.2f | Date: %s\n",
                        rs.getInt("transaction_id"), rs.getString("ticker"),
                        rs.getString("trans_type"), rs.getInt("quantity"),
                        rs.getDouble("price"), rs.getString("trans_date"));
            }
        }
    }

    // --- Get stock_id from ticker ---
    private static int getStockId(Connection conn, String ticker) throws SQLException {
        String query = "SELECT stock_id FROM stocks WHERE ticker=?";
        try (PreparedStatement pstmt = conn.prepareStatement(query)) {
            pstmt.setString(1, ticker.toUpperCase());
            ResultSet rs = pstmt.executeQuery();
            return rs.next() ? rs.getInt("stock_id") : -1;
        }
    }

    // --- Buy stock ---
    private static void buyStock(Connection conn, Scanner sc) throws SQLException {
        System.out.print("Enter Stock Ticker: ");
        String ticker = sc.nextLine().trim();
        int stockId = getStockId(conn, ticker);
        if (stockId == -1) { System.out.println("❌ Stock not found!"); return; }

        System.out.print("Enter Quantity: "); int qty = sc.nextInt();
        System.out.print("Enter Price: "); double price = sc.nextDouble(); sc.nextLine();

        String insertTxn = "INSERT INTO transactions (user_id, stock_id, trans_type, quantity, price, trans_date) " +
                           "VALUES (1, ?, 'BUY', ?, ?, DATE('now'))";
        try (PreparedStatement pstmt = conn.prepareStatement(insertTxn)) {
            pstmt.setInt(1, stockId); pstmt.setInt(2, qty); pstmt.setDouble(3, price); pstmt.executeUpdate();
        }

        String checkPortfolio = "SELECT quantity, avg_price FROM portfolio WHERE user_id=1 AND stock_id=?";
        try (PreparedStatement pstmt = conn.prepareStatement(checkPortfolio)) {
            pstmt.setInt(1, stockId); ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                int oldQty = rs.getInt("quantity"); double oldAvg = rs.getDouble("avg_price");
                int newQty = oldQty + qty; double newAvg = ((oldQty*oldAvg)+(qty*price))/newQty;
                String updatePortfolio = "UPDATE portfolio SET quantity=?, avg_price=? WHERE user_id=1 AND stock_id=?";
                try (PreparedStatement updateStmt = conn.prepareStatement(updatePortfolio)) {
                    updateStmt.setInt(1, newQty); updateStmt.setDouble(2, newAvg); updateStmt.setInt(3, stockId); updateStmt.executeUpdate();
                }
            } else {
                String insertPortfolio = "INSERT INTO portfolio (user_id, stock_id, quantity, avg_price) VALUES (1, ?, ?, ?)";
                try (PreparedStatement insertStmt = conn.prepareStatement(insertPortfolio)) {
                    insertStmt.setInt(1, stockId); insertStmt.setInt(2, qty); insertStmt.setDouble(3, price); insertStmt.executeUpdate();
                }
            }
        }
        System.out.println("✅ Buy recorded!");
    }

    // --- Sell stock ---
    private static void sellStock(Connection conn, Scanner sc) throws SQLException {
        System.out.print("Enter Stock Ticker: ");
        String ticker = sc.nextLine().trim();
        int stockId = getStockId(conn, ticker);
        if (stockId == -1) { System.out.println("❌ Stock not found!"); return; }

        System.out.print("Enter Quantity: "); int qty = sc.nextInt();
        System.out.print("Enter Price: "); double price = sc.nextDouble(); sc.nextLine();

        String checkPortfolio = "SELECT quantity FROM portfolio WHERE user_id=1 AND stock_id=?";
        try (PreparedStatement pstmt = conn.prepareStatement(checkPortfolio)) {
            pstmt.setInt(1, stockId); ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                int currentQty = rs.getInt("quantity");
                if (currentQty >= qty) {
                    String insertTxn = "INSERT INTO transactions (user_id, stock_id, trans_type, quantity, price, trans_date) " +
                                       "VALUES (1, ?, 'SELL', ?, ?, DATE('now'))";
                    try (PreparedStatement insertStmt = conn.prepareStatement(insertTxn)) {
                        insertStmt.setInt(1, stockId); insertStmt.setInt(2, qty); insertStmt.setDouble(3, price); insertStmt.executeUpdate();
                    }

                    int newQty = currentQty - qty;
                    if (newQty > 0) {
                        String updatePortfolio = "UPDATE portfolio SET quantity=? WHERE user_id=1 AND stock_id=?";
                        try (PreparedStatement updateStmt = conn.prepareStatement(updatePortfolio)) {
                            updateStmt.setInt(1, newQty); updateStmt.setInt(2, stockId); updateStmt.executeUpdate();
                        }
                    } else {
                        String deletePortfolio = "DELETE FROM portfolio WHERE user_id=1 AND stock_id=?";
                        try (PreparedStatement deleteStmt = conn.prepareStatement(deletePortfolio)) {
                            deleteStmt.setInt(1, stockId); deleteStmt.executeUpdate();
                        }
                    }
                    System.out.println("✅ Sell recorded!");
                } else { System.out.println("❌ Not enough stock to sell!"); }
            } else { System.out.println("❌ You don’t own this stock!"); }
        }
    }

    // --- View portfolio with current price and P/L ---
    private static void viewPortfolio(Connection conn) throws SQLException {
        String query = "SELECT p.stock_id, s.ticker, p.quantity, p.avg_price, " +
                       "(SELECT price FROM prices WHERE stock_id=p.stock_id ORDER BY price_date DESC LIMIT 1) AS current_price " +
                       "FROM portfolio p JOIN stocks s ON p.stock_id = s.stock_id WHERE user_id=1";
        try (Statement stmt = conn.createStatement()) {
            ResultSet rs = stmt.executeQuery(query);
            System.out.println("\n📊 Current Portfolio:");
            double totalValue = 0;
            while (rs.next()) {
                String ticker = rs.getString("ticker");
                int qty = rs.getInt("quantity");
                double avgPrice = rs.getDouble("avg_price");
                double currentPrice = rs.getDouble("current_price");
                double marketValue = currentPrice * qty;
                double profitLoss = (currentPrice - avgPrice) * qty;
                totalValue += marketValue;

                System.out.printf("Stock: %s | Qty: %d | Avg: %.2f | Current: %.2f | Market Value: %.2f | P/L: %.2f\n",
                        ticker, qty, avgPrice, currentPrice, marketValue, profitLoss);
            }
            System.out.printf("Total Portfolio Market Value: %.2f\n", totalValue);
        }
    }
}

package StockTradingPlatform;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;
import java.util.TreeMap;

/**
 * Stock Trading Platform (console-based simulation)
 *
 * Classes (OOP design):
 *   Stock        - one tradable stock with a price that changes every day
 *   Market       - collection of stocks + the current simulated day
 *   Transaction  - a single BUY or SELL record
 *   Holding      - shares of one stock owned by a user
 *   Snapshot     - portfolio value on a given day (for performance tracking)
 *   User         - cash, holdings, transactions and performance history
 *   DataStore    - file I/O to save/load the market and user portfolios
 *   StockTradingPlatform - menu / user interface (main class)
 *
 * Save the file as StockTradingPlatform.java
 */
public class StockTradingPlatform {

    private static final Scanner sc = new Scanner(System.in);
    private static final String MARKET_FILE = "market.txt";

    private static Market market;
    private static User user;

    public static void main(String[] args) {
        market = new Market();
        try {
            DataStore.loadMarket(market, MARKET_FILE);
        } catch (IOException e) {
            System.out.println("Could not read market file, starting a fresh market.");
        }

        System.out.println("=====================================");
        System.out.println("     STOCK TRADING PLATFORM (SIM)    ");
        System.out.println("=====================================");
        System.out.print("Enter your username: ");
        String name = sc.nextLine().trim();
        if (name.isEmpty()) name = "guest";

        String userFile = DataStore.userFileName(name);
        try {
            user = DataStore.loadUser(userFile);
        } catch (IOException e) {
            System.out.println("Could not read saved portfolio: " + e.getMessage());
            user = null;
        }

        if (user == null) {
            user = new User(name, User.STARTING_CASH);
            user.recordSnapshot(market);
            System.out.printf("New account created. Starting cash: $%,.2f%n", User.STARTING_CASH);
        } else {
            System.out.println("Welcome back, " + user.getName() + "! Portfolio loaded.");
        }

        int choice;
        do {
            printMenu();
            choice = readInt("Enter your choice: ");
            switch (choice) {
                case 1:
                    market.display();
                    break;
                case 2:
                    buyStock();
                    break;
                case 3:
                    sellStock();
                    break;
                case 4:
                    user.displayPortfolio(market);
                    break;
                case 5:
                    user.displayTransactions();
                    break;
                case 6:
                    advanceDays();
                    break;
                case 7:
                    user.displayPerformance(market);
                    break;
                case 8:
                    save();
                    break;
                case 0:
                    save();
                    System.out.println("Goodbye!");
                    break;
                default:
                    System.out.println("Invalid choice. Please try again.");
            }
        } while (choice != 0);
    }

    // ---------------- menu & actions ----------------

    private static void printMenu() {
        System.out.println("\n========== MAIN MENU (Day " + market.getDay() + ") ==========");
        System.out.println("1. View market data");
        System.out.println("2. Buy stock");
        System.out.println("3. Sell stock");
        System.out.println("4. View my portfolio");
        System.out.println("5. Transaction history");
        System.out.println("6. Advance market (simulate days)");
        System.out.println("7. Portfolio performance over time");
        System.out.println("8. Save data");
        System.out.println("0. Save & exit");
        System.out.println("=========================================");
    }

    private static void buyStock() {
        market.display();
        System.out.print("Enter stock symbol to BUY: ");
        Stock stock = market.getStock(sc.nextLine());
        if (stock == null) {
            System.out.println("Unknown symbol.");
            return;
        }
        int qty = readInt("Enter quantity: ");
        try {
            user.buy(stock, qty, market.getDay());
            System.out.printf("Bought %d share(s) of %s at $%.2f. Cash left: $%,.2f%n",
                    qty, stock.getSymbol(), stock.getPrice(), user.getCash());
        } catch (IllegalArgumentException e) {
            System.out.println("Order failed: " + e.getMessage());
        }
    }

    private static void sellStock() {
        user.displayPortfolio(market);
        System.out.print("Enter stock symbol to SELL: ");
        Stock stock = market.getStock(sc.nextLine());
        if (stock == null) {
            System.out.println("Unknown symbol.");
            return;
        }
        int qty = readInt("Enter quantity: ");
        try {
            user.sell(stock, qty, market.getDay());
            System.out.printf("Sold %d share(s) of %s at $%.2f. Cash now: $%,.2f%n",
                    qty, stock.getSymbol(), stock.getPrice(), user.getCash());
        } catch (IllegalArgumentException e) {
            System.out.println("Order failed: " + e.getMessage());
        }
    }

    private static void advanceDays() {
        int days = readInt("How many days to advance (1-30)? ");
        if (days < 1 || days > 30) {
            System.out.println("Please enter a number between 1 and 30.");
            return;
        }
        for (int i = 0; i < days; i++) {
            market.simulateDay();
            user.recordSnapshot(market);
        }
        System.out.println("Market advanced to day " + market.getDay() + ".");
        market.display();
    }

    private static void save() {
        try {
            DataStore.saveMarket(market, MARKET_FILE);
            DataStore.saveUser(user, DataStore.userFileName(user.getName()));
            System.out.println("Data saved.");
        } catch (IOException e) {
            System.out.println("Could not save data: " + e.getMessage());
        }
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = sc.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a whole number.");
            }
        }
    }
}

// =====================================================================
// Stock
// =====================================================================
class Stock {
    private final String symbol;
    private final String name;
    private final double volatility; // max daily move, e.g. 0.04 = 4%
    private double price;
    private double previousPrice;

    Stock(String symbol, String name, double price, double volatility) {
        this.symbol = symbol;
        this.name = name;
        this.price = price;
        this.previousPrice = price;
        this.volatility = volatility;
    }

    String getSymbol() { return symbol; }
    String getName() { return name; }
    double getPrice() { return price; }
    double getPreviousPrice() { return previousPrice; }

    void setPrices(double price, double previousPrice) {
        this.price = price;
        this.previousPrice = previousPrice;
    }

    /** Randomly moves the price by up to +/- volatility (with a tiny upward drift). */
    void simulateMove(Random rnd) {
        previousPrice = price;
        double change = (rnd.nextDouble() * 2 - 1) * volatility + 0.0005;
        price = Math.max(1.0, Math.round(price * (1 + change) * 100.0) / 100.0);
    }

    double getChange() { return price - previousPrice; }

    double getChangePercent() {
        return previousPrice == 0 ? 0 : (price - previousPrice) / previousPrice * 100.0;
    }
}

// =====================================================================
// Market
// =====================================================================
class Market {
    private final Map<String, Stock> stocks = new LinkedHashMap<>();
    private final Random rnd = new Random();
    private int day = 0;

    Market() {
        addStock(new Stock("AAPL", "Apple Inc.", 190.00, 0.030));
        addStock(new Stock("GOOG", "Alphabet Inc.", 140.00, 0.035));
        addStock(new Stock("MSFT", "Microsoft Corp.", 370.00, 0.028));
        addStock(new Stock("AMZN", "Amazon.com Inc.", 150.00, 0.040));
        addStock(new Stock("TSLA", "Tesla Inc.", 240.00, 0.060));
        addStock(new Stock("INFY", "Infosys Ltd.", 18.50, 0.032));
    }

    private void addStock(Stock s) {
        stocks.put(s.getSymbol(), s);
    }

    int getDay() { return day; }
    void setDay(int day) { this.day = day; }

    Iterable<Stock> getStocks() { return stocks.values(); }

    Stock getStock(String symbol) {
        if (symbol == null) return null;
        return stocks.get(symbol.trim().toUpperCase());
    }

    void simulateDay() {
        day++;
        for (Stock s : stocks.values()) {
            s.simulateMove(rnd);
        }
    }

    void display() {
        System.out.println("\n=============== MARKET DATA (Day " + day + ") ===============");
        System.out.printf("%-6s %-18s %10s %10s %9s%n", "Symbol", "Company", "Price", "Change", "Change %");
        System.out.println("--------------------------------------------------------");
        for (Stock s : stocks.values()) {
            System.out.printf("%-6s %-18s %10.2f %+10.2f %+8.2f%%%n",
                    s.getSymbol(), s.getName(), s.getPrice(), s.getChange(), s.getChangePercent());
        }
        System.out.println("========================================================");
    }
}

// =====================================================================
// Transaction
// =====================================================================
class Transaction {
    enum Type { BUY, SELL }

    private final int day;
    private final Type type;
    private final String symbol;
    private final int quantity;
    private final double price;

    Transaction(int day, Type type, String symbol, int quantity, double price) {
        this.day = day;
        this.type = type;
        this.symbol = symbol;
        this.quantity = quantity;
        this.price = price;
    }

    int getDay() { return day; }
    Type getType() { return type; }
    String getSymbol() { return symbol; }
    int getQuantity() { return quantity; }
    double getPrice() { return price; }
    double getTotal() { return quantity * price; }
}

// =====================================================================
// Holding
// =====================================================================
class Holding {
    private final String symbol;
    private int quantity;
    private double avgCost;

    Holding(String symbol, int quantity, double avgCost) {
        this.symbol = symbol;
        this.quantity = quantity;
        this.avgCost = avgCost;
    }

    String getSymbol() { return symbol; }
    int getQuantity() { return quantity; }
    double getAvgCost() { return avgCost; }

    void addShares(int qty, double price) {
        double totalCost = avgCost * quantity + price * qty;
        quantity += qty;
        avgCost = totalCost / quantity;
    }

    void removeShares(int qty) {
        quantity -= qty;
    }
}

// =====================================================================
// Snapshot (portfolio value on a given day)
// =====================================================================
class Snapshot {
    private final int day;
    private final double value;

    Snapshot(int day, double value) {
        this.day = day;
        this.value = value;
    }

    int getDay() { return day; }
    double getValue() { return value; }
}

// =====================================================================
// User
// =====================================================================
class User {
    static final double STARTING_CASH = 10000.0;

    private final String name;
    private final double initialCash;
    private double cash;
    private double realizedProfit;
    private final Map<String, Holding> holdings = new TreeMap<>();
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<Snapshot> history = new ArrayList<>();

    User(String name, double initialCash) {
        this.name = name;
        this.initialCash = initialCash;
        this.cash = initialCash;
    }

    String getName() { return name; }
    double getInitialCash() { return initialCash; }
    double getCash() { return cash; }
    double getRealizedProfit() { return realizedProfit; }
    Iterable<Holding> getHoldings() { return holdings.values(); }
    Iterable<Transaction> getTransactions() { return transactions; }
    Iterable<Snapshot> getHistory() { return history; }

    // ----- trading -----

    void buy(Stock stock, int qty, int day) {
        if (qty <= 0) throw new IllegalArgumentException("Quantity must be positive.");
        double cost = qty * stock.getPrice();
        if (cost > cash) {
            throw new IllegalArgumentException(
                    String.format("Insufficient funds. Need $%,.2f but have $%,.2f.", cost, cash));
        }
        cash -= cost;
        Holding h = holdings.get(stock.getSymbol());
        if (h == null) {
            holdings.put(stock.getSymbol(), new Holding(stock.getSymbol(), qty, stock.getPrice()));
        } else {
            h.addShares(qty, stock.getPrice());
        }
        transactions.add(new Transaction(day, Transaction.Type.BUY, stock.getSymbol(), qty, stock.getPrice()));
    }

    void sell(Stock stock, int qty, int day) {
        if (qty <= 0) throw new IllegalArgumentException("Quantity must be positive.");
        Holding h = holdings.get(stock.getSymbol());
        if (h == null || h.getQuantity() < qty) {
            int owned = (h == null) ? 0 : h.getQuantity();
            throw new IllegalArgumentException("You only own " + owned + " share(s) of " + stock.getSymbol() + ".");
        }
        cash += qty * stock.getPrice();
        realizedProfit += (stock.getPrice() - h.getAvgCost()) * qty;
        h.removeShares(qty);
        if (h.getQuantity() == 0) holdings.remove(stock.getSymbol());
        transactions.add(new Transaction(day, Transaction.Type.SELL, stock.getSymbol(), qty, stock.getPrice()));
    }

    // ----- valuation -----

    double getPortfolioValue(Market market) {
        double total = cash;
        for (Holding h : holdings.values()) {
            Stock s = market.getStock(h.getSymbol());
            if (s != null) total += h.getQuantity() * s.getPrice();
        }
        return total;
    }

    /** Stores today's portfolio value (replaces an existing entry for the same day). */
    void recordSnapshot(Market market) {
        Snapshot snap = new Snapshot(market.getDay(), getPortfolioValue(market));
        if (!history.isEmpty() && history.get(history.size() - 1).getDay() == snap.getDay()) {
            history.set(history.size() - 1, snap);
        } else {
            history.add(snap);
        }
    }

    // ----- used when loading from file -----
    void restoreState(double cash, double realizedProfit) {
        this.cash = cash;
        this.realizedProfit = realizedProfit;
    }
    void restoreHolding(Holding h) { holdings.put(h.getSymbol(), h); }
    void restoreTransaction(Transaction t) { transactions.add(t); }
    void restoreSnapshot(Snapshot s) { history.add(s); }

    // ----- display -----

    void displayPortfolio(Market market) {
        System.out.println("\n================= PORTFOLIO: " + name + " =================");
        if (holdings.isEmpty()) {
            System.out.println("You do not own any stocks yet.");
        } else {
            System.out.printf("%-6s %5s %10s %10s %12s %11s %8s%n",
                    "Symbol", "Qty", "Avg Cost", "Price", "Value", "P/L", "P/L %");
            System.out.println("------------------------------------------------------------------");
            for (Holding h : holdings.values()) {
                Stock s = market.getStock(h.getSymbol());
                double price = (s == null) ? h.getAvgCost() : s.getPrice();
                double value = h.getQuantity() * price;
                double pl = (price - h.getAvgCost()) * h.getQuantity();
                double plPct = h.getAvgCost() == 0 ? 0 : (price - h.getAvgCost()) / h.getAvgCost() * 100.0;
                System.out.printf("%-6s %5d %10.2f %10.2f %12.2f %+11.2f %+7.2f%%%n",
                        h.getSymbol(), h.getQuantity(), h.getAvgCost(), price, value, pl, plPct);
            }
            System.out.println("------------------------------------------------------------------");
        }
        double total = getPortfolioValue(market);
        double ret = total - initialCash;
        System.out.printf("Cash balance      : $%,.2f%n", cash);
        System.out.printf("Total value       : $%,.2f%n", total);
        System.out.printf("Realized profit   : %+,.2f%n", realizedProfit);
        System.out.printf("Overall return    : %+,.2f (%+.2f%%)%n", ret, ret / initialCash * 100.0);
        System.out.println("==================================================================");
    }

    void displayTransactions() {
        System.out.println("\n============ TRANSACTION HISTORY ============");
        if (transactions.isEmpty()) {
            System.out.println("No transactions yet.");
        } else {
            System.out.printf("%-4s %-5s %-6s %5s %10s %12s%n", "Day", "Type", "Symbol", "Qty", "Price", "Total");
            System.out.println("---------------------------------------------");
            for (Transaction t : transactions) {
                System.out.printf("%-4d %-5s %-6s %5d %10.2f %12.2f%n",
                        t.getDay(), t.getType(), t.getSymbol(), t.getQuantity(), t.getPrice(), t.getTotal());
            }
        }
        System.out.println("=============================================");
    }

    void displayPerformance(Market market) {
        recordSnapshot(market); // make sure the latest value is included
        System.out.println("\n========== PORTFOLIO PERFORMANCE OVER TIME ==========");
        System.out.printf("%-4s %12s %11s %9s  %s%n", "Day", "Value", "Change", "Return", "Chart");
        System.out.println("-----------------------------------------------------");

        double max = 0;
        for (Snapshot s : history) max = Math.max(max, s.getValue());

        double prev = initialCash;
        for (Snapshot s : history) {
            double change = s.getValue() - prev;
            double ret = (s.getValue() - initialCash) / initialCash * 100.0;
            int barLen = max == 0 ? 0 : (int) Math.round(s.getValue() / max * 25);
            System.out.printf("%-4d %12.2f %+11.2f %+8.2f%%  %s%n",
                    s.getDay(), s.getValue(), change, ret, "#".repeat(barLen));
            prev = s.getValue();
        }

        double min = Double.MAX_VALUE;
        for (Snapshot s : history) min = Math.min(min, s.getValue());
        System.out.println("-----------------------------------------------------");
        System.out.printf("Best value : $%,.2f%n", max);
        System.out.printf("Worst value: $%,.2f%n", min);
        System.out.printf("Current    : $%,.2f%n", history.get(history.size() - 1).getValue());
        System.out.println("=====================================================");
    }
}

// =====================================================================
// DataStore (file I/O)
// =====================================================================
class DataStore {

    static String userFileName(String name) {
        return "user_" + name.toLowerCase().replaceAll("[^a-z0-9]", "_") + ".txt";
    }

    // ----- market -----

    static void saveMarket(Market market, String path) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(path))) {
            pw.println("DAY|" + market.getDay());
            for (Stock s : market.getStocks()) {
                pw.println("STOCK|" + s.getSymbol() + "|" + s.getPrice() + "|" + s.getPreviousPrice());
            }
        }
    }

    static void loadMarket(Market market, String path) throws IOException {
        File f = new File(path);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\\|");
                if (p[0].equals("DAY")) {
                    market.setDay(Integer.parseInt(p[1]));
                } else if (p[0].equals("STOCK")) {
                    Stock s = market.getStock(p[1]);
                    if (s != null) s.setPrices(Double.parseDouble(p[2]), Double.parseDouble(p[3]));
                }
            }
        }
    }

    // ----- user -----

    static void saveUser(User user, String path) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(path))) {
            pw.println("USER|" + user.getName() + "|" + user.getInitialCash() + "|"
                    + user.getCash() + "|" + user.getRealizedProfit());
            for (Holding h : user.getHoldings()) {
                pw.println("HOLD|" + h.getSymbol() + "|" + h.getQuantity() + "|" + h.getAvgCost());
            }
            for (Transaction t : user.getTransactions()) {
                pw.println("TXN|" + t.getDay() + "|" + t.getType() + "|" + t.getSymbol() + "|"
                        + t.getQuantity() + "|" + t.getPrice());
            }
            for (Snapshot s : user.getHistory()) {
                pw.println("SNAP|" + s.getDay() + "|" + s.getValue());
            }
        }
    }

    /** Returns the loaded user, or null if no save file exists. */
    static User loadUser(String path) throws IOException {
        File f = new File(path);
        if (!f.exists()) return null;

        User user = null;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\\|");
                switch (p[0]) {
                    case "USER":
                        user = new User(p[1], Double.parseDouble(p[2]));
                        user.restoreState(Double.parseDouble(p[3]), Double.parseDouble(p[4]));
                        break;
                    case "HOLD":
                        if (user != null) {
                            user.restoreHolding(new Holding(p[1], Integer.parseInt(p[2]), Double.parseDouble(p[3])));
                        }
                        break;
                    case "TXN":
                        if (user != null) {
                            user.restoreTransaction(new Transaction(Integer.parseInt(p[1]),
                                    Transaction.Type.valueOf(p[2]), p[3],
                                    Integer.parseInt(p[4]), Double.parseDouble(p[5])));
                        }
                        break;
                    case "SNAP":
                        if (user != null) {
                            user.restoreSnapshot(new Snapshot(Integer.parseInt(p[1]), Double.parseDouble(p[2])));
                        }
                        break;
                    default:
                        break;
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Save file is corrupted (" + e.getMessage() + ")");
        }
        return user;
    }
}

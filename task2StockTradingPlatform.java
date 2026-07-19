import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
public class StockTradingPlatform {

    private static final Scanner scanner = new Scanner(System.in);
    private static final Market market = new Market();
    private static User currentUser;

    public static void main(String[] args) {
        System.out.println("========================================");
        System.out.println(" Welcome to the Java Stock Trading Platform");
        System.out.println("========================================");

        System.out.print("Enter username: ");
        String username = scanner.nextLine().trim();
        if (username.isEmpty()) username = "guest";

        currentUser = new User(username, 10000.00); // starting cash if no save found
        boolean loaded = PortfolioFileManager.load(currentUser);
        if (!loaded) {
            System.out.println("No saved portfolio found. Starting with $10,000.00 cash.");
        }

        runMenu();
    }

    private static void runMenu() {
        boolean running = true;
        while (running) {
            printMenu();
            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1":
                    market.displayMarketData();
                    break;
                case "2":
                    buyStock();
                    break;
                case "3":
                    sellStock();
                    break;
                case "4":
                    currentUser.getPortfolio().displayPortfolio(market);
                    break;
                case "5":
                    currentUser.getPortfolio().displayTransactionHistory();
                    break;
                case "6":
                    market.simulateMarketTick();
                    System.out.println("Market prices updated!");
                    break;
                case "7":
                    PortfolioFileManager.save(currentUser);
                    break;
                case "0":
                    PortfolioFileManager.save(currentUser);
                    System.out.println("Goodbye, " + currentUser.getUsername() + "!");
                    running = false;
                    break;
                default:
                    System.out.println("Invalid option. Please try again.");
            }
        }
        scanner.close();
    }

    private static void printMenu() {
        System.out.println("\n--------- MAIN MENU (" + currentUser.getUsername() + ") ---------");
        System.out.println("1. View Market Data");
        System.out.println("2. Buy Stock");
        System.out.println("3. Sell Stock");
        System.out.println("4. View Portfolio");
        System.out.println("5. View Transaction History");
        System.out.println("6. Simulate Market Movement (next tick)");
        System.out.println("7. Save Portfolio");
        System.out.println("0. Save & Exit");
        System.out.print("Choose an option: ");
    }

    private static void buyStock() {
        market.displayMarketData();
        System.out.print("Enter stock symbol to buy: ");
        String symbol = scanner.nextLine().trim().toUpperCase();
        Stock stock = market.getStock(symbol);
        if (stock == null) {
            System.out.println("Stock symbol not found.");
            return;
        }
        System.out.print("Enter quantity to buy: ");
        int qty = readInt();
        if (qty <= 0) {
            System.out.println("Quantity must be positive.");
            return;
        }
        double cost = qty * stock.getCurrentPrice();
        System.out.printf("Total cost: $%.2f (Available cash: $%.2f)%n",
                cost, currentUser.getPortfolio().getCashBalance());

        boolean success = currentUser.getPortfolio().buyStock(stock, qty);
        if (success) {
            System.out.println("Purchase successful!");
        } else {
            System.out.println("Purchase failed: insufficient funds.");
        }
    }

    private static void sellStock() {
        System.out.print("Enter stock symbol to sell: ");
        String symbol = scanner.nextLine().trim().toUpperCase();
        Stock stock = market.getStock(symbol);
        if (stock == null) {
            System.out.println("Stock symbol not found.");
            return;
        }
        Integer owned = currentUser.getPortfolio().getHoldings().get(symbol);
        if (owned == null || owned == 0) {
            System.out.println("You do not own any shares of " + symbol + ".");
            return;
        }
        System.out.println("You currently own " + owned + " shares of " + symbol + ".");
        System.out.print("Enter quantity to sell: ");
        int qty = readInt();
        if (qty <= 0) {
            System.out.println("Quantity must be positive.");
            return;
        }
        boolean success = currentUser.getPortfolio().sellStock(stock, qty);
        if (success) {
            System.out.printf("Sold %d shares of %s at $%.2f each.%n", qty, symbol, stock.getCurrentPrice());
        } else {
            System.out.println("Sale failed: not enough shares owned.");
        }
    }

    private static int readInt() {
        try {
            return Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}

class Stock {
    private final String symbol;
    private final String companyName;
    private double currentPrice;
    private final List<Double> priceHistory;
    private static final Random RANDOM = new Random();

    public Stock(String symbol, String companyName, double startingPrice) {
        this.symbol = symbol;
        this.companyName = companyName;
        this.currentPrice = startingPrice;
        this.priceHistory = new ArrayList<>();
        this.priceHistory.add(startingPrice);
    }

    /** Simulate a random price fluctuation (-3% to +3%). */
    public void updatePrice() {
        double changePercent = (RANDOM.nextDouble() * 6.0 - 3.0) / 100.0;
        currentPrice = round2(currentPrice * (1 + changePercent));
        if (currentPrice < 0.5) currentPrice = 0.5; // floor price
        priceHistory.add(currentPrice);
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public String getSymbol() { return symbol; }
    public String getCompanyName() { return companyName; }
    public double getCurrentPrice() { return currentPrice; }
    public List<Double> getPriceHistory() { return priceHistory; }

    public double getPreviousPrice() {
        if (priceHistory.size() < 2) return currentPrice;
        return priceHistory.get(priceHistory.size() - 2);
    }

    public double getChangePercent() {
        double prev = getPreviousPrice();
        if (prev == 0) return 0;
        return round2(((currentPrice - prev) / prev) * 100.0);
    }

    @Override
    public String toString() {
        double changePct = getChangePercent();
        String arrow = changePct >= 0 ? "▲" : "▼";
        return String.format("%-6s %-20s $%-10.2f %s %.2f%%",
                symbol, companyName, currentPrice, arrow, Math.abs(changePct));
    }
}

class Market {
    private final Map<String, Stock> stocks;

    public Market() {
        stocks = new LinkedHashMap<>();
        seedStocks();
    }

    private void seedStocks() {
        addStock(new Stock("AAPL", "Apple Inc.", 190.00));
        addStock(new Stock("GOOGL", "Alphabet Inc.", 140.00));
        addStock(new Stock("MSFT", "Microsoft Corp.", 410.00));
        addStock(new Stock("AMZN", "Amazon.com Inc.", 175.00));
        addStock(new Stock("TSLA", "Tesla Inc.", 250.00));
        addStock(new Stock("NFLX", "Netflix Inc.", 630.00));
        addStock(new Stock("NVDA", "NVIDIA Corp.", 120.00));
        addStock(new Stock("META", "Meta Platforms", 480.00));
    }

    public void addStock(Stock stock) {
        stocks.put(stock.getSymbol(), stock);
    }

    public Stock getStock(String symbol) {
        return stocks.get(symbol.toUpperCase());
    }

    public boolean hasStock(String symbol) {
        return stocks.containsKey(symbol.toUpperCase());
    }

    public Map<String, Stock> getAllStocks() {
        return stocks;
    }
    public void simulateMarketTick() {
        for (Stock s : stocks.values()) {
            s.updatePrice();
        }
    }

    public void displayMarketData() {
        System.out.println("\n===================== MARKET DATA =====================");
        System.out.printf("%-6s %-20s %-11s %s%n", "SYM", "COMPANY", "PRICE", "CHANGE");
        System.out.println("---------------------------------------------------------");
        for (Stock s : stocks.values()) {
            System.out.println(s);
        }
        System.out.println("=========================================================");
    }
}
class Transaction {
    public enum Type { BUY, SELL }

    private final Type type;
    private final String symbol;
    private final int quantity;
    private final double pricePerShare;
    private final LocalDateTime timestamp;
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public Transaction(Type type, String symbol, int quantity, double pricePerShare) {
        this.type = type;
        this.symbol = symbol;
        this.quantity = quantity;
        this.pricePerShare = pricePerShare;
        this.timestamp = LocalDateTime.now();
    }

    public Transaction(Type type, String symbol, int quantity, double pricePerShare, LocalDateTime timestamp) {
        this.type = type;
        this.symbol = symbol;
        this.quantity = quantity;
        this.pricePerShare = pricePerShare;
        this.timestamp = timestamp;
    }

    public Type getType() { return type; }
    public String getSymbol() { return symbol; }
    public int getQuantity() { return quantity; }
    public double getPricePerShare() { return pricePerShare; }
    public double getTotalValue() { return quantity * pricePerShare; }
    public LocalDateTime getTimestamp() { return timestamp; }

    public String toCsv() {
        return String.join(",",
                type.name(), symbol, String.valueOf(quantity),
                String.valueOf(pricePerShare), timestamp.format(FORMATTER));
    }

    public static Transaction fromCsv(String line) {
        String[] parts = line.split(",");
        Type t = Type.valueOf(parts[0]);
        String sym = parts[1];
        int qty = Integer.parseInt(parts[2]);
        double price = Double.parseDouble(parts[3]);
        LocalDateTime ts = LocalDateTime.parse(parts[4], FORMATTER);
        return new Transaction(t, sym, qty, price, ts);
    }

    @Override
    public String toString() {
        return String.format("[%s] %-4s %4d x %-6s @ $%-8.2f = $%.2f",
                timestamp.format(FORMATTER), type, quantity, symbol, pricePerShare, getTotalValue());
    }
}
class Portfolio {
    private double cashBalance;
    private final Map<String, Integer> holdings;      // symbol -> quantity
    private final Map<String, Double> avgCostBasis;   // symbol -> average buy price
    private final List<Transaction> transactionHistory;
    private final double initialDeposit;

    public Portfolio(double initialDeposit) {
        this.initialDeposit = initialDeposit;
        this.cashBalance = initialDeposit;
        this.holdings = new LinkedHashMap<>();
        this.avgCostBasis = new LinkedHashMap<>();
        this.transactionHistory = new ArrayList<>();
    }

    public double getCashBalance() { return cashBalance; }
    public Map<String, Integer> getHoldings() { return holdings; }
    public List<Transaction> getTransactionHistory() { return transactionHistory; }
    public double getInitialDeposit() { return initialDeposit; }
    public boolean buyStock(Stock stock, int quantity) {
        if (quantity <= 0) return false;
        double cost = stock.getCurrentPrice() * quantity;
        if (cost > cashBalance) return false;

        cashBalance -= cost;
        int currentQty = holdings.getOrDefault(stock.getSymbol(), 0);
        double currentAvg = avgCostBasis.getOrDefault(stock.getSymbol(), 0.0);

        double newTotalCost = (currentAvg * currentQty) + cost;
        int newQty = currentQty + quantity;
        avgCostBasis.put(stock.getSymbol(), newTotalCost / newQty);
        holdings.put(stock.getSymbol(), newQty);

        transactionHistory.add(new Transaction(Transaction.Type.BUY, stock.getSymbol(), quantity, stock.getCurrentPrice()));
        return true;
    }
    public boolean sellStock(Stock stock, int quantity) {
        if (quantity <= 0) return false;
        int currentQty = holdings.getOrDefault(stock.getSymbol(), 0);
        if (quantity > currentQty) return false;

        double proceeds = stock.getCurrentPrice() * quantity;
        cashBalance += proceeds;
        int remaining = currentQty - quantity;

        if (remaining == 0) {
            holdings.remove(stock.getSymbol());
            avgCostBasis.remove(stock.getSymbol());
        } else {
            holdings.put(stock.getSymbol(), remaining);
            // average cost basis stays the same for remaining shares
        }

        transactionHistory.add(new Transaction(Transaction.Type.SELL, stock.getSymbol(), quantity, stock.getCurrentPrice()));
        return true;
    }

    public double getAvgCost(String symbol) {
        return avgCostBasis.getOrDefault(symbol, 0.0);
    }
    public double getHoldingsValue(Market market) {
        double total = 0;
        for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
            Stock s = market.getStock(entry.getKey());
            if (s != null) total += s.getCurrentPrice() * entry.getValue();
        }
        return total;
    }

    /** Total portfolio value = cash + holdings value. */
    public double getTotalValue(Market market) {
        return cashBalance + getHoldingsValue(market);
    }

    public double getTotalGainLoss(Market market) {
        return getTotalValue(market) - initialDeposit;
    }

    public double getTotalGainLossPercent(Market market) {
        if (initialDeposit == 0) return 0;
        return (getTotalGainLoss(market) / initialDeposit) * 100.0;
    }

    public void displayPortfolio(Market market) {
        System.out.println("\n=================== PORTFOLIO SUMMARY ===================");
        System.out.printf("Cash Balance:      $%.2f%n", cashBalance);
        System.out.println("-----------------------------------------------------------");
        if (holdings.isEmpty()) {
            System.out.println("No current holdings.");
        } else {
            System.out.printf("%-6s %-8s %-10s %-10s %-10s %s%n",
                    "SYM", "QTY", "AVG COST", "PRICE", "VALUE", "GAIN/LOSS");
            for (Map.Entry<String, Integer> entry : holdings.entrySet()) {
                String sym = entry.getKey();
                int qty = entry.getValue();
                Stock stock = market.getStock(sym);
                double price = stock != null ? stock.getCurrentPrice() : 0;
                double avgCost = getAvgCost(sym);
                double value = price * qty;
                double gainLoss = value - (avgCost * qty);
                System.out.printf("%-6s %-8d $%-9.2f $%-9.2f $%-9.2f %s$%.2f%n",
                        sym, qty, avgCost, price, value,
                        gainLoss >= 0 ? "+" : "-", Math.abs(gainLoss));
            }
        }
        System.out.println("-----------------------------------------------------------");
        System.out.printf("Holdings Value:    $%.2f%n", getHoldingsValue(market));
        System.out.printf("Total Value:       $%.2f%n", getTotalValue(market));
        double gain = getTotalGainLoss(market);
        System.out.printf("Total Gain/Loss:   %s$%.2f (%.2f%%)%n",
                gain >= 0 ? "+" : "-", Math.abs(gain), getTotalGainLossPercent(market));
        System.out.println("=============================================================");
    }

    public void displayTransactionHistory() {
        System.out.println("\n================= TRANSACTION HISTORY =================");
        if (transactionHistory.isEmpty()) {
            System.out.println("No transactions yet.");
        } else {
            for (Transaction t : transactionHistory) {
                System.out.println(t);
            }
        }
        System.out.println("=========================================================");
    }
    public void restoreCash(double cash) { this.cashBalance = cash; }

    public void restoreHolding(String symbol, int qty, double avgCost) {
        holdings.put(symbol, qty);
        avgCostBasis.put(symbol, avgCost);
    }

    public void restoreTransaction(Transaction t) {
        transactionHistory.add(t);
    }
}
class User {
    private final String username;
    private final Portfolio portfolio;

    public User(String username, double startingCash) {
        this.username = username;
        this.portfolio = new Portfolio(startingCash);
    }

    public String getUsername() { return username; }
    public Portfolio getPortfolio() { return portfolio; }
}
class PortfolioFileManager {

    private static String fileFor(String username) {
        return username + "_portfolio.dat";
    }

    public static void save(User user) {
        String filename = fileFor(user.getUsername());
        Portfolio p = user.getPortfolio();
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filename))) {
            writer.write("CASH," + p.getCashBalance());
            writer.newLine();

            for (Map.Entry<String, Integer> entry : p.getHoldings().entrySet()) {
                String symbol = entry.getKey();
                int qty = entry.getValue();
                double avgCost = p.getAvgCost(symbol);
                writer.write("HOLDING," + symbol + "," + qty + "," + avgCost);
                writer.newLine();
            }

            for (Transaction t : p.getTransactionHistory()) {
                writer.write("TX," + t.toCsv());
                writer.newLine();
            }

            System.out.println("Portfolio saved to " + filename);
        } catch (IOException e) {
            System.out.println("Error saving portfolio: " + e.getMessage());
        }
    }

    /** Loads portfolio data into the given user if a save file exists. */
    public static boolean load(User user) {
        String filename = fileFor(user.getUsername());
        File file = new File(filename);
        if (!file.exists()) {
            return false;
        }

        Portfolio p = user.getPortfolio();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split(",", 2);
                switch (parts[0]) {
                    case "CASH":
                        p.restoreCash(Double.parseDouble(parts[1]));
                        break;
                    case "HOLDING": {
                        String[] h = parts[1].split(",");
                        String symbol = h[0];
                        int qty = Integer.parseInt(h[1]);
                        double avgCost = Double.parseDouble(h[2]);
                        p.restoreHolding(symbol, qty, avgCost);
                        break;
                    }
                    case "TX": {
                        Transaction t = Transaction.fromCsv(parts[1]);
                        p.restoreTransaction(t);
                        break;
                    }
                    default:
                        // ignore unknown lines
                        break;
                }
            }
            System.out.println("Portfolio loaded from " + filename);
            return true;
        } catch (IOException e) {
            System.out.println("Error loading portfolio: " + e.getMessage());
            return false;
        }
    }
}

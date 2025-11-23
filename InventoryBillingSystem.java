import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

/**
 * Inventory Billing System - Console MVP
 * Single-file Java application. Compile with:
 *   javac Main.java
 * Run with:
 *   java Main
 *
 * Features:
 * - Inventory CRUD (add, view, update, delete, list)
 * - Persist inventory to CSV file (inventory.csv)
 * - Create bills: select items, check stock, calculate subtotal, tax, total
 * - Input validation and friendly console menus
 */
public class Main {
    private static final String INVENTORY_FILE = "inventory.csv";
    private static final Scanner scanner = new Scanner(System.in);
    private static Inventory inventory = new Inventory();

    public static void main(String[] args) {
        System.out.println("=== Inventory Billing System (Console) ===");
        inventory.loadFromFile(INVENTORY_FILE);
        boolean running = true;
        while (running) {
            showMainMenu();
            int choice = readInt("Choose option: ", 1, 8);
            switch (choice) {
                case 1 -> addItemFlow();
                case 2 -> updateItemFlow();
                case 3 -> deleteItemFlow();
                case 4 -> inventory.listItems();
                case 5 -> createBillFlow();
                case 6 -> inventory.saveToFile(INVENTORY_FILE);
                case 7 -> inventory.loadFromFile(INVENTORY_FILE);
                case 8 -> {
                    System.out.println("Exiting... saving inventory.");
                    inventory.saveToFile(INVENTORY_FILE);
                    running = false;
                }
                default -> System.out.println("Invalid choice.");
            }
            System.out.println();
        }
        scanner.close();
    }

    private static void showMainMenu() {
        System.out.println("\nMain Menu:");
        System.out.println("1. Add Item");
        System.out.println("2. Update Item");
        System.out.println("3. Delete Item");
        System.out.println("4. List Items");
        System.out.println("5. Create Bill");
        System.out.println("6. Save Inventory to file");
        System.out.println("7. Load Inventory from file");
        System.out.println("8. Exit");
    }

    private static void addItemFlow() {
        System.out.println("-- Add New Item --");
        String name = readNonEmptyString("Item name: ");
        BigDecimal price = readBigDecimal("Price (per unit): ", BigDecimal.ZERO, null);
        int qty = readInt("Quantity in stock: ", 0, Integer.MAX_VALUE);
        Item item = new Item(inventory.getNextId(), name, price, qty);
        inventory.addItem(item);
        System.out.println("Item added: " + item);
    }

    private static void updateItemFlow() {
        System.out.println("-- Update Item --");
        int id = readInt("Enter item id to update: ", 1, Integer.MAX_VALUE);
        Item it = inventory.findById(id);
        if (it == null) {
            System.out.println("Item not found with id=" + id);
            return;
        }
        System.out.println("Found: " + it);
        String name = readStringOrDefault("New name (enter to keep): ", it.getName());
        BigDecimal price = readBigDecimalOrDefault("New price (enter to keep): ", it.getPrice());
        int qty = readIntOrDefault("New qty in stock (enter to keep): ", it.getQtyInStock());
        it.setName(name);
        it.setPrice(price);
        it.setQtyInStock(qty);
        System.out.println("Item updated: " + it);
    }

    private static void deleteItemFlow() {
        System.out.println("-- Delete Item --");
        int id = readInt("Enter item id to delete: ", 1, Integer.MAX_VALUE);
        boolean removed = inventory.deleteItem(id);
        if (removed) System.out.println("Deleted item id=" + id);
        else System.out.println("Item not found with id=" + id);
    }

    private static void createBillFlow() {
        System.out.println("-- Create Bill --");
        Billing billing = new Billing();
        boolean adding = true;
        while (adding) {
            inventory.listItems();
            int id = readInt("Enter item id to add to bill (0 to finish): ", 0, Integer.MAX_VALUE);
            if (id == 0) break;
            Item it = inventory.findById(id);
            if (it == null) { System.out.println("Invalid id."); continue; }
            System.out.println("Selected: " + it.getName() + " | Stock=" + it.getQtyInStock() + " | Price=" + it.getPrice());
            int qty = readInt("Quantity: ", 1, it.getQtyInStock());
            billing.addItem(it, qty);
            System.out.println("Added to bill: " + it.getName() + " x " + qty);
            adding = yesNo("Add more items? (y/n): ");
        }
        if (billing.isEmpty()) { System.out.println("No items in bill. Aborting."); return; }
        // Calculate totals
        BigDecimal taxPercent = new BigDecimal("5"); // 5% tax example
        billing.setTaxPercent(taxPercent);
        Billing.Invoice invoice = billing.generateInvoice();
        // Print invoice
        invoice.print();
        boolean confirm = yesNo("Confirm and finalize bill (reduce stock)? (y/n): ");
        if (confirm) {
            // Deduct stock
            for (Billing.InvoiceLine line : invoice.getLines()) {
                inventory.reduceStock(line.getItemId(), line.getQty());
            }
            System.out.println("Bill finalized. Stock updated.");
            // Optionally save inventory automatically
            inventory.saveToFile(INVENTORY_FILE);
        } else {
            System.out.println("Bill cancelled. No changes made to stock.");
        }
    }

    // ----------------- Input helpers -----------------
    private static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                int v = Integer.parseInt(line);
                if (v < min || v > max) throw new NumberFormatException();
                return v;
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid integer between " + min + " and " + max + ".");
            }
        }
    }

    private static int readIntOrDefault(String prompt, int defaultVal) {
        System.out.print(prompt);
        String line = scanner.nextLine().trim();
        if (line.isEmpty()) return defaultVal;
        try { return Integer.parseInt(line); } catch (NumberFormatException e) { System.out.println("Invalid, keeping default."); return defaultVal; }
    }

    private static BigDecimal readBigDecimal(String prompt, BigDecimal min, BigDecimal max) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                BigDecimal bd = new BigDecimal(line).setScale(2, RoundingMode.HALF_UP);
                if (min != null && bd.compareTo(min) < 0) throw new NumberFormatException();
                if (max != null && bd.compareTo(max) > 0) throw new NumberFormatException();
                return bd;
            } catch (Exception e) {
                System.out.println("Please enter a valid decimal number (e.g. 12.50).");
            }
        }
    }

    private static BigDecimal readBigDecimalOrDefault(String prompt, BigDecimal defaultVal) {
        System.out.print(prompt);
        String line = scanner.nextLine().trim();
        if (line.isEmpty()) return defaultVal;
        try { return new BigDecimal(line).setScale(2, RoundingMode.HALF_UP); } catch (Exception e) { System.out.println("Invalid, keeping default."); return defaultVal; }
    }

    private static String readNonEmptyString(String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = scanner.nextLine().trim();
            if (!s.isEmpty()) return s;
            System.out.println("Input cannot be empty.");
        }
    }

    private static String readStringOrDefault(String prompt, String defaultVal) {
        System.out.print(prompt);
        String s = scanner.nextLine().trim();
        return s.isEmpty() ? defaultVal : s;
    }

    private static boolean yesNo(String prompt) {
        while (true) {
            System.out.print(prompt);
            String s = scanner.nextLine().trim().toLowerCase();
            if (s.equals("y") || s.equals("yes")) return true;
            if (s.equals("n") || s.equals("no")) return false;
            System.out.println("Enter y/yes or n/no.");
        }
    }
}

// ----------------- Data classes -----------------
class Item {
    private final int id;
    private String name;
    private BigDecimal price; // per unit
    private int qtyInStock;

    public Item(int id, String name, BigDecimal price, int qtyInStock) {
        this.id = id;
        this.name = name;
        this.price = price.setScale(2, RoundingMode.HALF_UP);
        this.qtyInStock = qtyInStock;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public int getQtyInStock() { return qtyInStock; }

    public void setName(String name) { this.name = name; }
    public void setPrice(BigDecimal price) { this.price = price.setScale(2, RoundingMode.HALF_UP); }
    public void setQtyInStock(int qtyInStock) { this.qtyInStock = qtyInStock; }

    @Override
    public String toString() {
        return String.format("[%d] %s | Price: %s | Stock: %d", id, name, price.toPlainString(), qtyInStock);
    }
}

class Inventory {
    private final List<Item> items = new ArrayList<>();
    private int nextId = 1;

    public int getNextId() { return nextId++; }

    public void addItem(Item item) { items.add(item); }

    public Item findById(int id) {
        for (Item it : items) if (it.getId() == id) return it;
        return null;
    }

    public boolean deleteItem(int id) {
        Iterator<Item> it = items.iterator();
        while (it.hasNext()) {
            if (it.next().getId() == id) { it.remove(); return true; }
        }
        return false;
    }

    public void listItems() {
        if (items.isEmpty()) { System.out.println("Inventory is empty."); return; }
        System.out.println("\nInventory:");
        System.out.println(String.format("%5s | %-20s | %10s | %6s", "ID", "Name", "Price", "Stock"));
        System.out.println("----------------------------------------------------");
        for (Item it : items) {
            System.out.println(String.format("%5d | %-20s | %10s | %6d", it.getId(), it.getName(), it.getPrice().toPlainString(), it.getQtyInStock()));
        }
    }

    public boolean reduceStock(int id, int qty) {
        Item it = findById(id);
        if (it == null) return false;
        if (it.getQtyInStock() < qty) return false;
        it.setQtyInStock(it.getQtyInStock() - qty);
        return true;
    }

    // ----------------- Persistence -----------------
    public void saveToFile(String filename) {
        try (BufferedWriter bw = Files.newBufferedWriter(Paths.get(filename))) {
            // header
            bw.write("id,name,price,qty\n");
            for (Item it : items) {
                // simple CSV escaping for commas
                String name = it.getName().replace("\"", "\'" );
                bw.write(String.format("%d,%s,%s,%d\n", it.getId(), name, it.getPrice().toPlainString(), it.getQtyInStock()));
            }
            System.out.println("Inventory saved to " + filename);
        } catch (IOException e) {
            System.out.println("Failed to save inventory: " + e.getMessage());
        }
    }

    public void loadFromFile(String filename) {
        items.clear(); nextId = 1;
        if (!Files.exists(Paths.get(filename))) {
            System.out.println("No inventory file found, starting with empty inventory.");
            return;
        }
        try (BufferedReader br = Files.newBufferedReader(Paths.get(filename))) {
            String line = br.readLine(); // header
            while ((line = br.readLine()) != null) {
               String[] parts = line.split(",", -1);
                if (parts.length < 4) continue;
                int id = Integer.parseInt(parts[0]);
                String name = parts[1];
                BigDecimal price = new BigDecimal(parts[2]).setScale(2, RoundingMode.HALF_UP);
                int qty = Integer.parseInt(parts[3]);
                Item it = new Item(id, name, price, qty);
                items.add(it);
                if (id >= nextId) nextId = id + 1;
            }
            System.out.println("Inventory loaded from " + filename + ". Items=" + items.size());
        } catch (IOException e) {
            System.out.println("Failed to load inventory: " + e.getMessage());
        }
    }
}

class Billing {
    private final List<BillItem> billItems = new ArrayList<>();
    private BigDecimal taxPercent = BigDecimal.ZERO; // e.g. 5 for 5%

    public void addItem(Item item, int qty) { billItems.add(new BillItem(item.getId(), item.getName(), item.getPrice(), qty)); }
    public boolean isEmpty() { return billItems.isEmpty(); }
    public void setTaxPercent(BigDecimal taxPercent) { this.taxPercent = taxPercent; }

    public Invoice generateInvoice() {
        List<InvoiceLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (BillItem bi : billItems) {
            BigDecimal lineTotal = bi.getPrice().multiply(new BigDecimal(bi.getQty()));
            lineTotal = lineTotal.setScale(2, RoundingMode.HALF_UP);
            lines.add(new InvoiceLine(bi.getItemId(), bi.getName(), bi.getQty(), bi.getPrice(), lineTotal));
            subtotal = subtotal.add(lineTotal);
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(taxPercent).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(tax).setScale(2, RoundingMode.HALF_UP);
        return new Invoice(lines, subtotal, tax, total);
    }

    static class BillItem {
        private final int itemId;
        private final String name;
        private final BigDecimal price;
        private final int qty;
        public BillItem(int itemId, String name, BigDecimal price, int qty) { this.itemId = itemId; this.name = name; this.price = price; this.qty = qty; }
        public int getItemId() { return itemId; } public String getName() { return name; } public BigDecimal getPrice() { return price; } public int getQty() { return qty; }
    }

    // Invoice representation
    static class Invoice {
        private final List<InvoiceLine> lines;
        private final BigDecimal subtotal;
        private final BigDecimal tax;
        private final BigDecimal total;
        public Invoice(List<InvoiceLine> lines, BigDecimal subtotal, BigDecimal tax, BigDecimal total) { this.lines = lines; this.subtotal = subtotal; this.tax = tax; this.total = total; }
        public List<InvoiceLine> getLines() { return lines; }
        public void print() {
            System.out.println("\n======= INVOICE =======");
            System.out.println(String.format("%4s | %-20s | %6s | %8s | %8s", "ID", "Name", "Qty", "Price", "LineTotal"));
            System.out.println("---------------------------------------------------------------");
            for (InvoiceLine l : lines) {
                System.out.println(String.format("%4d | %-20s | %6d | %8s | %8s", l.getItemId(), l.getName(), l.getQty(), l.getPrice().toPlainString(), l.getLineTotal().toPlainString()));
            }
            System.out.println("---------------------------------------------------------------");
            System.out.println(String.format("%38s %10s", "Subtotal:", subtotal.toPlainString()));
            System.out.println(String.format("%38s %10s", "Tax:", tax.toPlainString()));
            System.out.println(String.format("%38s %10s", "TOTAL:", total.toPlainString()));
            System.out.println("========================\n");
        }
    }

    static class InvoiceLine {
        private final int itemId; private final String name; private final int qty; private final BigDecimal price; private final BigDecimal lineTotal;
        public InvoiceLine(int itemId, String name, int qty, BigDecimal price, BigDecimal lineTotal) { this.itemId = itemId; this.name = name; this.qty = qty; this.price = price; this.lineTotal = lineTotal; }
        public int getItemId() { return itemId; } public String getName() { return name; } public int getQty() { return qty; } public BigDecimal getPrice() { return price; } public BigDecimal getLineTotal() { return lineTotal; }
    }
}

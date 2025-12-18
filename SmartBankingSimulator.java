package number;
import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class SmartBankingSimulator {
    public static void main(String[] args) {
        Bank bank = Bank.loadFromFile("bank.db");
        if (bank == null) bank = new Bank();

        if (!bank.hasUser("admin")) {
            bank.registerUser("admin", "admin123", true);
            System.out.println("Admin account created (username: admin | password: admin123)");
        }

        Scanner sc = new Scanner(System.in);
        while (true) {
            System.out.println("\n=== SMART BANKING SIMULATOR ===");
            System.out.println("1) Register");
            System.out.println("2) Login");
            System.out.println("3) Save & Exit");
            System.out.print("Choose: ");
            String choice = sc.nextLine();

            switch (choice) {
                case "1":
                    System.out.print("Choose username: ");
                    String u = sc.nextLine();

                    if (!u.matches("[a-zA-Z0-9]{3,20}")) {
                        System.out.println("Invalid username. Use letters and numbers, 3-20 chars.");
                        break;
                    }

                    System.out.print("Choose password: ");
                    String p = sc.nextLine();

                    if (!p.matches("[a-zA-Z0-9]{1,16}")) {
                        System.out.println("Invalid password. Use only letters and numbers (max 16 characters).");
                        break;
                    }

                    if (bank.registerUser(u, p, false))
                        System.out.println("Registration successful.");
                    else
                        System.out.println("Account already registered.");
                    break;

                case "2":
                    System.out.print("Username: ");
                    String usr = sc.nextLine();
                    System.out.print("Password: ");
                    String pw = sc.nextLine();

                    User user = bank.login(usr, pw);
                    if (user == null) {
                        System.out.println("Invalid login.");
                    } else {
                        System.out.println("Login successful.");
                        if (user.isAdmin())
                            adminMenu(bank, user, sc);
                        else
                            userMenu(bank, user, sc);
                    }
                    break;

                case "3":
                    bank.saveToFile("bank.db");
                    System.out.println("Saved. Exiting...");
                    sc.close();
                    return;

                default:
                    System.out.println("Invalid option.");
            }
        }
    }

    private static void adminMenu(Bank bank, User admin, Scanner sc) {
        while (true) {
            System.out.println("\n--- ADMIN MENU ---");
            System.out.println("1) List users");
            System.out.println("2) View user accounts");
            System.out.println("3) Change interest rate");
            System.out.println("4) Apply monthly interest");
            System.out.println("5) Logout");

            System.out.print("Choose: ");
            String c = sc.nextLine();

            switch (c) {
                case "1":
                    bank.listUsers();
                    break;
                case "2":
                    System.out.print("Enter username: ");
                    bank.printUserAccounts(sc.nextLine());
                    break;
                case "3":
                    System.out.print("New annual interest %: ");
                    try {
                        bank.setSavingsAnnualInterestPercent(Double.parseDouble(sc.nextLine()));
                        System.out.println("Updated.");
                    } catch (Exception e) {
                        System.out.println("Invalid value.");
                    }
                    break;
                case "4":
                    bank.applyMonthlyInterestToAllSavings();
                    System.out.println("Interest applied.");
                    break;
                case "5":
                    return;
                default:
                    System.out.println("Invalid option.");
            }
            bank.saveToFile("bank.db");
        }
    }

    private static void userMenu(Bank bank, User user, Scanner sc) {
        while (true) {
            System.out.println("\n--- USER MENU (" + user.getUsername() + ") ---");
            System.out.println("1) Create account");
            System.out.println("2) View accounts");
            System.out.println("3) Deposit");
            System.out.println("4) Withdraw");
            System.out.println("5) Transfer");
            System.out.println("6) View statement");
            System.out.println("7) Logout");
            System.out.print("Choose: ");

            String c = sc.nextLine();
            switch (c) {
                case "1":
                    System.out.print("Account type (SAVINGS/CHECKING): ");
                    Account a = bank.createAccount(user.getUsername(), sc.nextLine());
                    System.out.println("Created account ID: " + a.getId());
                    break;
                case "2":
                    bank.printUserAccounts(user.getUsername());
                    break;
                case "3":
                    System.out.print("Account ID: ");
                    String dId = sc.nextLine();
                    System.out.print("Amount: ");
                    try {
                        double amt = Double.parseDouble(sc.nextLine());
                        if (bank.deposit(user.getUsername(), dId, amt))
                            System.out.println("Deposited.");
                        else
                            System.out.println("Invalid option.");
                    } catch (Exception e) {
                        System.out.println("Invalid option.");
                    }
                    break;
                case "4":
                    System.out.print("Account ID: ");
                    String wId = sc.nextLine();
                    System.out.print("Amount: ");
                    try {
                        double amt = Double.parseDouble(sc.nextLine());
                        if (bank.withdraw(user.getUsername(), wId, amt))
                            System.out.println("Withdrawn.");
                        else
                            System.out.println("Invalid option: Insufficient balance.");
                    } catch (Exception e) {
                        System.out.println("Invalid option.");
                    }
                    break;
                case "5":
                    System.out.print("From account ID: ");
                    String f = sc.nextLine();
                    System.out.print("To account ID: ");
                    String t = sc.nextLine();
                    System.out.print("Amount: ");
                    try {
                        double amt = Double.parseDouble(sc.nextLine());
                        if (bank.transfer(user.getUsername(), f, t, amt))
                            System.out.println("Transfer successful.");
                        else
                            System.out.println("Invalid option: Insufficient balance or invalid account.");
                    } catch (Exception e) {
                        System.out.println("Invalid option.");
                    }
                    break;
                case "6":
                    System.out.print("Account ID: ");
                    bank.printStatement(user.getUsername(), sc.nextLine());
                    break;
                case "7":
                    return;
                default:
                    System.out.println("Invalid option.");
            }
            bank.saveToFile("bank.db");
        }
    }
}

/* ---------- BANK CLASSES ------------- */

class Bank implements Serializable {
    private static final long serialVersionUID = 1L;
    private Map<String, User> users = new HashMap<>();
    private Map<String, Account> accounts = new HashMap<>();
    private double interest = 3.0;

    public boolean hasUser(String name) { return users.containsKey(name); }

    public boolean registerUser(String username, String password, boolean admin) {
        if (users.containsKey(username)) return false;
        users.put(username, new User(username, Utils.hash(password), admin));
        return true;
    }

    public User login(String username, String password) {
        User u = users.get(username);
        if (u != null && u.getPasswordHash().equals(Utils.hash(password)))
            return u;
        return null;
    }

    public Account createAccount(String username, String type) {
        Account a = new Account(username, type);
        accounts.put(a.getId(), a);
        users.get(username).addAccountId(a.getId());
        return a;
    }

    public boolean deposit(String username, String id, double amt) {
        if (amt <= 0) return false;
        Account a = accounts.get(id);
        if (a == null || !a.getOwnerUsername().equals(username)) return false;
        a.deposit(amt, "Deposit");
        return true;
    }

    public boolean withdraw(String username, String id, double amt) {
        Account a = accounts.get(id);
        if (a == null || !a.getOwnerUsername().equals(username)) return false;
        return a.withdraw(amt, "Withdraw");
    }

    public boolean transfer(String username, String fromId, String toId, double amt) {
        Account from = accounts.get(fromId);
        Account to = accounts.get(toId);
        if (from == null || to == null) return false;
        if (!from.getOwnerUsername().equals(username)) return false;
        if (amt <= 0 || amt > from.getBalance()) return false;
        from.withdraw(amt, "Transfer to " + toId);
        to.deposit(amt, "Transfer from " + fromId);
        return true;
    }

    public void printUserAccounts(String username) {
        User u = users.get(username);
        if (u == null) { System.out.println("No such user."); return; }
        System.out.println("\nAccounts of " + username + ":");
        for (String id : u.getAccountIds())
            System.out.println(accounts.get(id));
    }

    public void printStatement(String username, String id) {
        Account a = accounts.get(id);
        if (a == null || !a.getOwnerUsername().equals(username)) {
            System.out.println("No access.");
            return;
        }
        System.out.println("\n--- STATEMENT for " + id + " ---");
        for (Transaction t : a.getTransactions())
            System.out.println(t);
    }

    public void listUsers() {
        System.out.println("Users:");
        for (User u : users.values())
            System.out.println("- " + u.getUsername());
    }

    public void setSavingsAnnualInterestPercent(double r) { interest = r; }

    public void applyMonthlyInterestToAllSavings() {
        double rate = interest / 1200;
        for (Account a : accounts.values()) {
            if (a.getType().equals("SAVINGS")) {
                a.deposit(a.getBalance() * rate, "Monthly interest");
            }
        }
    }

    public void saveToFile(String name) {
        try (ObjectOutputStream o = new ObjectOutputStream(new FileOutputStream(name))) {
            o.writeObject(this);
        } catch (Exception ignored) {}
    }

    public static Bank loadFromFile(String name) {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(name))) {
            return (Bank) in.readObject();
        } catch (Exception e) { return null; }
    }
}

/* ---------- OTHER CLASSES ------------- */

class User implements Serializable {
    private static final long serialVersionUID = 1L;
    private String username, passwordHash;
    private boolean admin;
    private List<String> accountIds = new ArrayList<>();

    public User(String username, String hash, boolean admin) {
        this.username = username;
        this.passwordHash = hash;
        this.admin = admin;
    }

    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isAdmin() { return admin; }
    public void addAccountId(String id) { accountIds.add(id); }
    public List<String> getAccountIds() { return accountIds; }
}

class Account implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String ownerUsername;
    private String type;
    private double balance = 0;
    private List<Transaction> transactions = new ArrayList<>();

    public Account(String owner, String type) {
        this.ownerUsername = owner;
        this.type = type.toUpperCase();
        this.id = "A-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public String getId() { return id; }
    public String getOwnerUsername() { return ownerUsername; }
    public String getType() { return type; }
    public double getBalance() { return balance; }
    public List<Transaction> getTransactions() { return transactions; }

    public void deposit(double amt, String note) {
        balance += amt;
        transactions.add(new Transaction("CREDIT", amt, note));
    }

    public boolean withdraw(double amt, String note) {
        if (amt <= 0 || amt > balance) return false;
        balance -= amt;
        transactions.add(new Transaction("DEBIT", amt, note));
        return true;
    }

    public String toString() {
        return id + " | " + type + " | Balance: " + String.format("%.2f", balance);
    }
}

class Transaction implements Serializable {
    private static final long serialVersionUID = 1L;
    private String type;
    private double amount;
    private String note;
    private String timestamp;

    public Transaction(String type, double amount, String note) {
        this.type = type;
        this.amount = amount;
        this.note = note;
        this.timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    public String toString() {
        return timestamp + " | " + type + " | " + amount + " | " + note;
    }
}

class Utils {
    public static String hash(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] b = md.digest(s.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte x : b) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return s;
        }
    }
}
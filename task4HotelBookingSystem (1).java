import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * HotelBookingSystem.java
 * ---------------------------------------------------------------------------
 * A complete, self-contained Java Hotel Room Search / Booking / Management
 * System in a single file.
 *
 *  - OOP design: Room, RoomCategory (enum), Guest, Reservation, Payment,
 *    HotelDataStore (persistence layer), HotelBookingSystem (console app /
 *    controller).
 *  - Room categorization: STANDARD, DELUXE, SUITE (each with its own base
 *    nightly rate and short description).
 *  - Search rooms by category and/or date-range availability.
 *  - Make reservations (with automatic total-cost calculation based on
 *    nights stayed) and cancel existing reservations (which frees the room
 *    back up for the cancelled date range).
 *  - Simulated payment processing: generates a transaction ID, "processes"
 *    the payment, and stores payment status against the reservation.
 *  - Booking details view: look up a reservation by ID or by guest name to
 *    see full details (room, dates, cost, payment status).
 *  - File I/O persistence: rooms and reservations are stored in plain text
 *    files (rooms.txt, reservations.txt) in the working directory, so data
 *    survives across program runs. No external database/libraries needed.
 *
 * HOW TO COMPILE & RUN
 * ---------------------------------------------------------------------------
 *   javac HotelBookingSystem.java
 *   java HotelBookingSystem
 * ---------------------------------------------------------------------------
 */
public class HotelBookingSystem {

    public static void main(String[] args) {
        HotelDataStore store = new HotelDataStore("rooms.txt", "reservations.txt");
        store.loadAll();
        ConsoleApp app = new ConsoleApp(store);
        app.run();
    }

    // =========================================================================
    //  DOMAIN MODEL
    // =========================================================================

    /** Room category with a base nightly rate and description. */
    enum RoomCategory {
        STANDARD(1500.0, "Cozy room with essential amenities"),
        DELUXE(3000.0, "Spacious room with premium furnishings and a view"),
        SUITE(6000.0, "Luxury suite with separate living area and top amenities");

        final double baseRate;
        final String description;

        RoomCategory(double baseRate, String description) {
            this.baseRate = baseRate;
            this.description = description;
        }

        static RoomCategory fromString(String s) {
            for (RoomCategory c : values()) {
                if (c.name().equalsIgnoreCase(s.trim())) return c;
            }
            throw new IllegalArgumentException("Unknown category: " + s);
        }
    }

    /** A physical hotel room. */
    static class Room {
        final String roomNumber;
        final RoomCategory category;
        final double pricePerNight;
        boolean active; // false = removed/decommissioned

        Room(String roomNumber, RoomCategory category, double pricePerNight, boolean active) {
            this.roomNumber = roomNumber;
            this.category = category;
            this.pricePerNight = pricePerNight;
            this.active = active;
        }

        String toFileLine() {
            return String.join("|", roomNumber, category.name(),
                    String.valueOf(pricePerNight), String.valueOf(active));
        }

        static Room fromFileLine(String line) {
            String[] p = line.split("\\|");
            return new Room(p[0], RoomCategory.valueOf(p[1]), Double.parseDouble(p[2]), Boolean.parseBoolean(p[3]));
        }

        @Override
        public String toString() {
            return String.format("Room %-6s | %-8s | Rs.%,8.2f/night | %s",
                    roomNumber, category, pricePerNight, category.description);
        }
    }

    enum ReservationStatus { CONFIRMED, CANCELLED }
    enum PaymentStatus { PENDING, PAID, FAILED, REFUNDED }

    /** A booking made by a guest for a specific room and date range. */
    static class Reservation {
        final String reservationId;
        final String guestName;
        final String guestPhone;
        final String roomNumber;
        final LocalDate checkIn;
        final LocalDate checkOut;
        final double totalAmount;
        ReservationStatus status;
        PaymentStatus paymentStatus;
        String transactionId;

        static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE;

        Reservation(String reservationId, String guestName, String guestPhone, String roomNumber,
                    LocalDate checkIn, LocalDate checkOut, double totalAmount,
                    ReservationStatus status, PaymentStatus paymentStatus, String transactionId) {
            this.reservationId = reservationId;
            this.guestName = guestName;
            this.guestPhone = guestPhone;
            this.roomNumber = roomNumber;
            this.checkIn = checkIn;
            this.checkOut = checkOut;
            this.totalAmount = totalAmount;
            this.status = status;
            this.paymentStatus = paymentStatus;
            this.transactionId = transactionId == null ? "-" : transactionId;
        }

        long nights() {
            return ChronoUnit.DAYS.between(checkIn, checkOut);
        }

        boolean overlaps(LocalDate inDate, LocalDate outDate) {
            return status == ReservationStatus.CONFIRMED
                    && inDate.isBefore(checkOut) && outDate.isAfter(checkIn);
        }

        String toFileLine() {
            return String.join("|", reservationId, guestName, guestPhone, roomNumber,
                    checkIn.format(FMT), checkOut.format(FMT), String.valueOf(totalAmount),
                    status.name(), paymentStatus.name(), transactionId);
        }

        static Reservation fromFileLine(String line) {
            String[] p = line.split("\\|", -1);
            return new Reservation(p[0], p[1], p[2], p[3],
                    LocalDate.parse(p[4], FMT), LocalDate.parse(p[5], FMT),
                    Double.parseDouble(p[6]), ReservationStatus.valueOf(p[7]),
                    PaymentStatus.valueOf(p[8]), p[9]);
        }

        void printDetails(Room room) {
            System.out.println("---------------------------------------------------");
            System.out.println("Reservation ID : " + reservationId);
            System.out.println("Guest Name     : " + guestName);
            System.out.println("Phone          : " + guestPhone);
            System.out.println("Room           : " + roomNumber + (room != null ? " (" + room.category + ")" : ""));
            System.out.println("Check-in       : " + checkIn);
            System.out.println("Check-out      : " + checkOut);
            System.out.println("Nights         : " + nights());
            System.out.printf ("Total Amount   : Rs.%,.2f%n", totalAmount);
            System.out.println("Status         : " + status);
            System.out.println("Payment Status : " + paymentStatus);
            System.out.println("Transaction ID : " + transactionId);
            System.out.println("---------------------------------------------------");
        }
    }

    // =========================================================================
    //  PAYMENT SIMULATION
    // =========================================================================
    static class PaymentGateway {
        private static final Random RNG = new Random();

        /** Simulates contacting a payment processor. ~92% success rate. */
        static PaymentResult process(double amount, String cardLast4) {
            System.out.println("Processing payment of Rs." + String.format("%,.2f", amount)
                    + " on card ending " + cardLast4 + " ...");
            try { Thread.sleep(400); } catch (InterruptedException ignored) {}

            boolean success = RNG.nextInt(100) < 92; // simulate occasional failure
            String txnId = "TXN" + System.currentTimeMillis() + RNG.nextInt(1000);
            if (success) {
                System.out.println("Payment SUCCESSFUL. Transaction ID: " + txnId);
                return new PaymentResult(true, txnId);
            } else {
                System.out.println("Payment FAILED. Please try again.");
                return new PaymentResult(false, "-");
            }
        }
    }

    static class PaymentResult {
        final boolean success;
        final String transactionId;
        PaymentResult(boolean success, String transactionId) {
            this.success = success;
            this.transactionId = transactionId;
        }
    }

    // =========================================================================
    //  PERSISTENCE LAYER  (File I/O acting as the "database")
    // =========================================================================
    static class HotelDataStore {
        private final String roomsFile;
        private final String reservationsFile;
        private final Map<String, Room> rooms = new LinkedHashMap<>();
        private final Map<String, Reservation> reservations = new LinkedHashMap<>();

        HotelDataStore(String roomsFile, String reservationsFile) {
            this.roomsFile = roomsFile;
            this.reservationsFile = reservationsFile;
        }

        void loadAll() {
            loadRooms();
            loadReservations();
        }

        private void loadRooms() {
            File f = new File(roomsFile);
            if (!f.exists()) {
                seedDefaultRooms();
                saveRooms();
                return;
            }
            try {
                for (String line : Files.readAllLines(f.toPath())) {
                    if (line.trim().isEmpty()) continue;
                    Room r = Room.fromFileLine(line);
                    rooms.put(r.roomNumber, r);
                }
            } catch (IOException e) {
                System.err.println("Error loading rooms: " + e.getMessage());
            }
        }

        private void loadReservations() {
            File f = new File(reservationsFile);
            if (!f.exists()) return;
            try {
                for (String line : Files.readAllLines(f.toPath())) {
                    if (line.trim().isEmpty()) continue;
                    Reservation r = Reservation.fromFileLine(line);
                    reservations.put(r.reservationId, r);
                }
            } catch (IOException e) {
                System.err.println("Error loading reservations: " + e.getMessage());
            }
        }

        private void seedDefaultRooms() {
            String[] standard = {"101", "102", "103", "104"};
            String[] deluxe   = {"201", "202", "203"};
            String[] suite    = {"301", "302"};
            for (String rn : standard) rooms.put(rn, new Room(rn, RoomCategory.STANDARD, RoomCategory.STANDARD.baseRate, true));
            for (String rn : deluxe)   rooms.put(rn, new Room(rn, RoomCategory.DELUXE, RoomCategory.DELUXE.baseRate, true));
            for (String rn : suite)    rooms.put(rn, new Room(rn, RoomCategory.SUITE, RoomCategory.SUITE.baseRate, true));
        }

        void saveRooms() {
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(roomsFile))) {
                for (Room r : rooms.values()) { bw.write(r.toFileLine()); bw.newLine(); }
            } catch (IOException e) {
                System.err.println("Error saving rooms: " + e.getMessage());
            }
        }

        void saveReservations() {
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(reservationsFile))) {
                for (Reservation r : reservations.values()) { bw.write(r.toFileLine()); bw.newLine(); }
            } catch (IOException e) {
                System.err.println("Error saving reservations: " + e.getMessage());
            }
        }

        Collection<Room> getAllRooms() { return rooms.values(); }
        Room getRoom(String roomNumber) { return rooms.get(roomNumber); }
        void addRoom(Room r) { rooms.put(r.roomNumber, r); saveRooms(); }

        Collection<Reservation> getAllReservations() { return reservations.values(); }
        Reservation getReservation(String id) { return reservations.get(id); }
        void addReservation(Reservation r) { reservations.put(r.reservationId, r); saveReservations(); }
        void updateReservation(Reservation r) { reservations.put(r.reservationId, r); saveReservations(); }

        /** Rooms of a given category (or all if category is null) that are free for the whole date range. */
        List<Room> findAvailableRooms(RoomCategory category, LocalDate checkIn, LocalDate checkOut) {
            List<Room> result = new ArrayList<>();
            for (Room room : rooms.values()) {
                if (!room.active) continue;
                if (category != null && room.category != category) continue;
                boolean free = reservations.values().stream()
                        .noneMatch(res -> res.roomNumber.equals(room.roomNumber) && res.overlaps(checkIn, checkOut));
                if (free) result.add(room);
            }
            result.sort(Comparator.comparing(r -> r.roomNumber));
            return result;
        }

        List<Reservation> findByGuestName(String name) {
            List<Reservation> out = new ArrayList<>();
            for (Reservation r : reservations.values()) {
                if (r.guestName.equalsIgnoreCase(name.trim())) out.add(r);
            }
            return out;
        }

        String nextReservationId() {
            return "RES" + (1000 + reservations.size() + 1);
        }
    }

    // =========================================================================
    //  CONSOLE APPLICATION / CONTROLLER
    // =========================================================================
    static class ConsoleApp {
        private final HotelDataStore store;
        private final Scanner sc = new Scanner(System.in);
        private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE; // yyyy-MM-dd

        ConsoleApp(HotelDataStore store) { this.store = store; }

        void run() {
            System.out.println("=====================================================");
            System.out.println("      WELCOME TO THE JAVA HOTEL BOOKING SYSTEM       ");
            System.out.println("=====================================================");
            boolean running = true;
            while (running) {
                printMenu();
                String choice = sc.nextLine().trim();
                switch (choice) {
                    case "1": searchRooms(); break;
                    case "2": bookRoom(); break;
                    case "3": cancelReservation(); break;
                    case "4": viewBookingDetails(); break;
                    case "5": viewAllReservations(); break;
                    case "6": addRoomAdmin(); break;
                    case "7": running = false; break;
                    default: System.out.println("Invalid choice. Try again.");
                }
            }
            System.out.println("Thank you for using the Hotel Booking System. Goodbye!");
        }

        private void printMenu() {
            System.out.println("\n--------------------- MAIN MENU ---------------------");
            System.out.println("1. Search available rooms");
            System.out.println("2. Book a room (make reservation)");
            System.out.println("3. Cancel a reservation");
            System.out.println("4. View booking details");
            System.out.println("5. View all reservations");
            System.out.println("6. [Admin] Add a new room");
            System.out.println("7. Exit");
            System.out.print("Enter choice: ");
        }

        // ---- 1. Search ----------------------------------------------------------
        private void searchRooms() {
            System.out.println("\n-- Search Rooms --");
            RoomCategory category = readOptionalCategory();
            LocalDate[] dates = readDateRange();
            List<Room> available = store.findAvailableRooms(category, dates[0], dates[1]);
            if (available.isEmpty()) {
                System.out.println("No rooms available for the selected criteria.");
                return;
            }
            System.out.println("\nAvailable rooms from " + dates[0] + " to " + dates[1] + ":");
            for (Room r : available) System.out.println("  " + r);
        }

        // ---- 2. Book -------------------------------------------------------------
        private void bookRoom() {
            System.out.println("\n-- Book a Room --");
            RoomCategory category = readOptionalCategory();
            LocalDate[] dates = readDateRange();
            List<Room> available = store.findAvailableRooms(category, dates[0], dates[1]);
            if (available.isEmpty()) {
                System.out.println("Sorry, no rooms available for that selection.");
                return;
            }
            System.out.println("Available rooms:");
            for (Room r : available) System.out.println("  " + r);

            System.out.print("Enter room number to book: ");
            String roomNumber = sc.nextLine().trim();
            Room room = available.stream().filter(r -> r.roomNumber.equals(roomNumber)).findFirst().orElse(null);
            if (room == null) {
                System.out.println("Invalid room number selection.");
                return;
            }

            System.out.print("Enter guest name: ");
            String name = sc.nextLine().trim();
            System.out.print("Enter guest phone: ");
            String phone = sc.nextLine().trim();

            long nights = ChronoUnit.DAYS.between(dates[0], dates[1]);
            double total = nights * room.pricePerNight;
            System.out.printf("Total for %d night(s) at Rs.%,.2f/night = Rs.%,.2f%n", nights, room.pricePerNight, total);

            System.out.print("Proceed to payment simulation? (y/n): ");
            if (!sc.nextLine().trim().equalsIgnoreCase("y")) {
                System.out.println("Booking cancelled before payment.");
                return;
            }

            System.out.print("Enter last 4 digits of card: ");
            String card = sc.nextLine().trim();
            PaymentResult result = PaymentGateway.process(total, card);

            String resId = store.nextReservationId();
            PaymentStatus payStatus = result.success ? PaymentStatus.PAID : PaymentStatus.FAILED;
            ReservationStatus resStatus = result.success ? ReservationStatus.CONFIRMED : ReservationStatus.CANCELLED;

            Reservation reservation = new Reservation(resId, name, phone, room.roomNumber,
                    dates[0], dates[1], total, resStatus, payStatus, result.transactionId);
            store.addReservation(reservation);

            if (result.success) {
                System.out.println("\nBooking CONFIRMED! Your reservation ID is: " + resId);
                reservation.printDetails(room);
            } else {
                System.out.println("\nBooking could not be completed because payment failed. You may try again.");
            }
        }

        // ---- 3. Cancel -----------------------------------------------------------
        private void cancelReservation() {
            System.out.println("\n-- Cancel Reservation --");
            System.out.print("Enter reservation ID: ");
            String id = sc.nextLine().trim();
            Reservation res = store.getReservation(id);
            if (res == null) {
                System.out.println("No reservation found with ID " + id);
                return;
            }
            if (res.status == ReservationStatus.CANCELLED) {
                System.out.println("This reservation is already cancelled.");
                return;
            }
            res.printDetails(store.getRoom(res.roomNumber));
            System.out.print("Confirm cancellation? (y/n): ");
            if (!sc.nextLine().trim().equalsIgnoreCase("y")) {
                System.out.println("Cancellation aborted.");
                return;
            }
            res.status = ReservationStatus.CANCELLED;
            if (res.paymentStatus == PaymentStatus.PAID) {
                res.paymentStatus = PaymentStatus.REFUNDED;
                System.out.println("Simulated refund of Rs." + String.format("%,.2f", res.totalAmount) + " issued.");
            }
            store.updateReservation(res);
            System.out.println("Reservation " + id + " has been cancelled. The room is now available for those dates.");
        }

        // ---- 4. View details -------------------------------------------------------
        private void viewBookingDetails() {
            System.out.println("\n-- View Booking Details --");
            System.out.println("1. Search by Reservation ID");
            System.out.println("2. Search by Guest Name");
            System.out.print("Choice: ");
            String c = sc.nextLine().trim();
            if (c.equals("1")) {
                System.out.print("Enter reservation ID: ");
                String id = sc.nextLine().trim();
                Reservation res = store.getReservation(id);
                if (res == null) System.out.println("No reservation found with that ID.");
                else res.printDetails(store.getRoom(res.roomNumber));
            } else if (c.equals("2")) {
                System.out.print("Enter guest name: ");
                String name = sc.nextLine().trim();
                List<Reservation> list = store.findByGuestName(name);
                if (list.isEmpty()) System.out.println("No reservations found for that guest.");
                else for (Reservation r : list) r.printDetails(store.getRoom(r.roomNumber));
            } else {
                System.out.println("Invalid choice.");
            }
        }

        // ---- 5. View all -----------------------------------------------------------
        private void viewAllReservations() {
            System.out.println("\n-- All Reservations --");
            Collection<Reservation> all = store.getAllReservations();
            if (all.isEmpty()) {
                System.out.println("No reservations yet.");
                return;
            }
            System.out.printf("%-8s %-15s %-6s %-12s %-12s %-12s %-10s %-10s%n",
                    "ID", "Guest", "Room", "Check-in", "Check-out", "Amount", "Status", "Payment");
            for (Reservation r : all) {
                System.out.printf("%-8s %-15s %-6s %-12s %-12s Rs.%-9.2f %-10s %-10s%n",
                        r.reservationId, r.guestName, r.roomNumber, r.checkIn, r.checkOut,
                        r.totalAmount, r.status, r.paymentStatus);
            }
        }

        // ---- 6. Admin: add room -----------------------------------------------------
        private void addRoomAdmin() {
            System.out.println("\n-- Add New Room (Admin) --");
            System.out.print("Enter room number: ");
            String num = sc.nextLine().trim();
            if (store.getRoom(num) != null) {
                System.out.println("A room with that number already exists.");
                return;
            }
            RoomCategory cat = readCategory();
            double price = readOptionalPrice(cat.baseRate);
            Room room = new Room(num, cat, price, true);
            store.addRoom(room);
            System.out.println("Room added: " + room);
        }

        // ---- Input helpers -----------------------------------------------------------
        private RoomCategory readCategory() {
            while (true) {
                System.out.print("Enter category (STANDARD / DELUXE / SUITE): ");
                try {
                    return RoomCategory.fromString(sc.nextLine());
                } catch (IllegalArgumentException e) {
                    System.out.println("Invalid category, please try again.");
                }
            }
        }

        /** Reads an optional price from the console; blank keeps the default, invalid input re-prompts instead of crashing. */
        private double readOptionalPrice(double defaultValue) {
            while (true) {
                System.out.print("Enter price per night (blank = category default Rs." + defaultValue + "): ");
                String priceStr = sc.nextLine().trim();
                if (priceStr.isEmpty()) return defaultValue;
                try {
                    double value = Double.parseDouble(priceStr);
                    if (value <= 0) {
                        System.out.println("Price must be greater than zero. Please try again.");
                        continue;
                    }
                    return value;
                } catch (NumberFormatException e) {
                    System.out.println("Invalid number. Please enter a numeric price (e.g. 2500 or 2500.50).");
                }
            }
        }

        private RoomCategory readOptionalCategory() {
            System.out.print("Filter by category (STANDARD / DELUXE / SUITE / blank for any): ");
            String s = sc.nextLine().trim();
            if (s.isEmpty()) return null;
            try {
                return RoomCategory.fromString(s);
            } catch (IllegalArgumentException e) {
                System.out.println("Unrecognized category, showing all categories instead.");
                return null;
            }
        }

        private LocalDate[] readDateRange() {
            LocalDate checkIn = readDate("Enter check-in date (yyyy-MM-dd): ");
            LocalDate checkOut;
            while (true) {
                checkOut = readDate("Enter check-out date (yyyy-MM-dd): ");
                if (checkOut.isAfter(checkIn)) break;
                System.out.println("Check-out must be after check-in. Please try again.");
            }
            return new LocalDate[]{checkIn, checkOut};
        }

        private LocalDate readDate(String prompt) {
            while (true) {
                System.out.print(prompt);
                String s = sc.nextLine().trim();
                try {
                    return LocalDate.parse(s, FMT);
                } catch (Exception e) {
                    System.out.println("Invalid date format. Use yyyy-MM-dd (e.g. 2026-08-15).");
                }
            }
        }
    }
}

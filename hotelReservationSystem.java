import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Scanner;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Hotel Reservation System — single-file edition.
 *
 * Everything (models, payment simulation, file storage, business logic,
 * console UI) lives in this one file for easy copy/paste and compiling,
 * while still keeping clean OOP separation between classes.
 *
 * Compile & run:
 *   javac HotelReservationSystem.java
 *   java HotelReservationSystem
 */
public class hotelReservationSystem { 

    public static void main(String[] args) {
        new ConsoleApp(new HotelService("data")).run();
    }
}

// ======================================================================
// MODEL
// ======================================================================

/** Categorisation of rooms, each with a default base price per night. */
enum RoomType {
    STANDARD(1500.0),
    DELUXE(2500.0),
    SUITE(4000.0);

    private final double basePrice;

    RoomType(double basePrice) {
        this.basePrice = basePrice;
    }

    public double getBasePrice() {
        return basePrice;
    }
}

enum ReservationStatus {
    CONFIRMED,
    CANCELLED
}

/** A single hotel room. */
class Room {
    private final int roomNumber;
    private final RoomType type;
    private final double pricePerNight;
    private boolean available;

    Room(int roomNumber, RoomType type, double pricePerNight, boolean available) {
        this.roomNumber = roomNumber;
        this.type = type;
        this.pricePerNight = pricePerNight;
        this.available = available;
    }

    int getRoomNumber() {
        return roomNumber;
    }

    RoomType getType() {
        return type;
    }

    double getPricePerNight() {
        return pricePerNight;
    }

    boolean isAvailable() {
        return available;
    }

    void setAvailable(boolean available) {
        this.available = available;
    }

    /** Serialises this room to a single CSV line for file storage. */
    String toCsv() {
        return roomNumber + "," + type.name() + "," + pricePerNight + "," + available;
    }

    /** Rebuilds a Room from a CSV line produced by {@link #toCsv()}. */
    static Room fromCsv(String line) {
        String[] p = line.split(",");
        return new Room(Integer.parseInt(p[0]), RoomType.valueOf(p[1]),
                Double.parseDouble(p[2]), Boolean.parseBoolean(p[3]));
    }

    @Override
    public String toString() {
        return String.format("Room #%-4d | %-8s | Rs.%-9.2f/night | %s",
                roomNumber, type, pricePerNight, available ? "AVAILABLE" : "OCCUPIED");
    }
}

/** The person a reservation is made for. */
class Guest {
    private final String name;
    private final String email;
    private final String phone;

    Guest(String name, String email, String phone) {
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    String getName() {
        return name;
    }

    String getEmail() {
        return email;
    }

    String getPhone() {
        return phone;
    }

    @Override
    public String toString() {
        return name + " (" + email + ", " + phone + ")";
    }
}

/** A booking linking a Guest to a Room for a date range. */
class Reservation {
    private final String reservationId;
    private final Room room;
    private final Guest guest;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final double totalAmount;
    private ReservationStatus status;
    private final String paymentId;

    Reservation(String reservationId, Room room, Guest guest, LocalDate checkIn, LocalDate checkOut,
                double totalAmount, ReservationStatus status, String paymentId) {
        this.reservationId = reservationId;
        this.room = room;
        this.guest = guest;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.totalAmount = totalAmount;
        this.status = status;
        this.paymentId = paymentId;
    }

    String getReservationId() {
        return reservationId;
    }

    Room getRoom() {
        return room;
    }

    ReservationStatus getStatus() {
        return status;
    }

    void setStatus(ReservationStatus status) {
        this.status = status;
    }

    /** Serialises this reservation to a single CSV line for file storage. */
    String toCsv() {
        return String.join(",",
                reservationId,
                String.valueOf(room.getRoomNumber()),
                guest.getName(),
                guest.getEmail(),
                guest.getPhone(),
                checkIn.toString(),
                checkOut.toString(),
                String.valueOf(totalAmount),
                status.name(),
                paymentId);
    }

    @Override
    public String toString() {
        return String.format(
                "Reservation [%s]%n  Guest      : %s%n  Room       : #%d (%s)%n  Check-in   : %s%n"
                        + "  Check-out  : %s%n  Amount     : Rs.%.2f%n  Status     : %s%n  Payment ID : %s",
                reservationId, guest, room.getRoomNumber(), room.getType(),
                checkIn, checkOut, totalAmount, status, paymentId);
    }
}

// ======================================================================
// PAYMENT SIMULATION
// ======================================================================

/** Result of a simulated payment transaction. */
class Payment {
    private final String paymentId;
    private final boolean success;
    private final double amount;
    private final String method;

    Payment(String paymentId, double amount, String method, boolean success) {
        this.paymentId = paymentId;
        this.amount = amount;
        this.method = method;
        this.success = success;
    }

    String getPaymentId() {
        return paymentId;
    }

    boolean isSuccess() {
        return success;
    }

    double getAmount() {
        return amount;
    }

    String getMethod() {
        return method;
    }

    @Override
    public String toString() {
        return String.format("Payment[id=%s, amount=Rs.%.2f, method=%s, success=%s]",
                paymentId, amount, method, success);
    }
}

/**
 * Fakes a payment gateway: generates a transaction id and randomly
 * succeeds or fails, so the rest of the system can be built and tested
 * without a real payment provider.
 */
class PaymentSimulator {
    private static final int SUCCESS_RATE_PERCENT = 95;
    private final Random random = new Random();

    Payment process(double amount, String method) {
        String paymentId = "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        boolean success = random.nextInt(100) < SUCCESS_RATE_PERCENT;
        try {
            Thread.sleep(300); // simulate processing delay
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new Payment(paymentId, amount, method, success);
    }
}

// ======================================================================
// FILE I/O (persistence)
// ======================================================================

/**
 * Handles all File I/O for the hotel system: rooms and reservations are
 * persisted as plain CSV text files so data survives between runs.
 */
class FileStorage {
    private final Path roomsFile;
    private final Path reservationsFile;

    FileStorage(String dataDir) {
        try {
            Files.createDirectories(Paths.get(dataDir));
        } catch (IOException e) {
            throw new RuntimeException("Could not create data directory: " + dataDir, e);
        }
        this.roomsFile = Paths.get(dataDir, "rooms.csv");
        this.reservationsFile = Paths.get(dataDir, "reservations.csv");
    }

    List<Room> loadRooms() {
        List<Room> rooms = new ArrayList<>();
        if (!Files.exists(roomsFile)) {
            return rooms;
        }
        try (BufferedReader reader = Files.newBufferedReader(roomsFile)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    rooms.add(Room.fromCsv(line));
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load rooms", e);
        }
        return rooms;
    }

    void saveRooms(List<Room> rooms) {
        try (BufferedWriter writer = Files.newBufferedWriter(roomsFile)) {
            for (Room room : rooms) {
                writer.write(room.toCsv());
                writer.newLine();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to save rooms", e);
        }
    }

    /**
     * @param roomIndex lookup of room number -> Room, used to relink each
     *                  stored reservation back to its live Room object.
     */
    List<Reservation> loadReservations(Map<Integer, Room> roomIndex) {
        List<Reservation> reservations = new ArrayList<>();
        if (!Files.exists(reservationsFile)) {
            return reservations;
        }
        try (BufferedReader reader = Files.newBufferedReader(reservationsFile)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] p = line.split(",", -1);
                String reservationId = p[0];
                int roomNumber = Integer.parseInt(p[1]);
                Guest guest = new Guest(p[2], p[3], p[4]);
                LocalDate checkIn = LocalDate.parse(p[5]);
                LocalDate checkOut = LocalDate.parse(p[6]);
                double amount = Double.parseDouble(p[7]);
                ReservationStatus status = ReservationStatus.valueOf(p[8]);
                String paymentId = p[9];

                Room room = roomIndex.get(roomNumber);
                if (room == null) {
                    continue; // room no longer exists; skip orphaned record
                }
                reservations.add(new Reservation(reservationId, room, guest, checkIn, checkOut,
                        amount, status, paymentId));
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to load reservations", e);
        }
        return reservations;
    }

    void saveReservations(List<Reservation> reservations) {
        try (BufferedWriter writer = Files.newBufferedWriter(reservationsFile)) {
            for (Reservation reservation : reservations) {
                writer.write(reservation.toCsv());
                writer.newLine();
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to save reservations", e);
        }
    }
}

// ======================================================================
// SERVICE (business logic)
// ======================================================================

/**
 * Core of the system: owns the in-memory room/reservation state, applies
 * business rules, and delegates persistence to FileStorage.
 */
class HotelService {
    private final FileStorage storage;
    private final PaymentSimulator paymentSimulator = new PaymentSimulator();
    private final List<Room> rooms;
    private final List<Reservation> reservations;
    private int reservationCounter;

    HotelService(String dataDir) {
        this.storage = new FileStorage(dataDir);
        this.rooms = storage.loadRooms();
        if (rooms.isEmpty()) {
            seedRooms();
            storage.saveRooms(rooms);
        }

        Map<Integer, Room> roomIndex = rooms.stream()
                .collect(Collectors.toMap(Room::getRoomNumber, r -> r));
        this.reservations = storage.loadReservations(roomIndex);
        this.reservationCounter = reservations.size();
    }

    /** Populates a fresh installation with a starter set of rooms. */
    private void seedRooms() {
        int number = 101;
        for (int i = 0; i < 5; i++) {
            rooms.add(new Room(number++, RoomType.STANDARD, RoomType.STANDARD.getBasePrice(), true));
        }
        for (int i = 0; i < 3; i++) {
            rooms.add(new Room(number++, RoomType.DELUXE, RoomType.DELUXE.getBasePrice(), true));
        }
        for (int i = 0; i < 2; i++) {
            rooms.add(new Room(number++, RoomType.SUITE, RoomType.SUITE.getBasePrice(), true));
        }
    }

    List<Room> searchAvailableRooms(RoomType typeFilter) {
        return rooms.stream()
                .filter(Room::isAvailable)
                .filter(r -> typeFilter == null || r.getType() == typeFilter)
                .sorted(Comparator.comparingInt(Room::getRoomNumber))
                .collect(Collectors.toList());
    }

    List<Room> getAllRooms() {
        return rooms.stream()
                .sorted(Comparator.comparingInt(Room::getRoomNumber))
                .collect(Collectors.toList());
    }

    Optional<Room> findRoom(int roomNumber) {
        return rooms.stream().filter(r -> r.getRoomNumber() == roomNumber).findFirst();
    }

    /**
     * Books a room after validating dates and availability, and running a
     * simulated payment. Throws if any rule is violated so the caller can
     * show a clear error message.
     */
    Reservation bookRoom(int roomNumber, Guest guest, LocalDate checkIn, LocalDate checkOut,
                          String paymentMethod) {
        Room room = findRoom(roomNumber)
                .orElseThrow(() -> new IllegalArgumentException("Room " + roomNumber + " does not exist"));
        if (!room.isAvailable()) {
            throw new IllegalStateException("Room " + roomNumber + " is not available");
        }
        if (!checkOut.isAfter(checkIn)) {
            throw new IllegalArgumentException("Check-out date must be after check-in date");
        }

        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        double totalAmount = nights * room.getPricePerNight();

        Payment payment = paymentSimulator.process(totalAmount, paymentMethod);
        if (!payment.isSuccess()) {
            throw new IllegalStateException("Payment declined. Please try again.");
        }
        // Surface the payment details so amount/method are actually used,
        // not just carried around unread inside the Payment object.
        System.out.printf("Payment successful: Rs.%.2f via %s (Payment ID: %s)%n",
                payment.getAmount(), payment.getMethod(), payment.getPaymentId());

        room.setAvailable(false);
        String reservationId = "RES-" + String.format("%04d", ++reservationCounter);
        Reservation reservation = new Reservation(reservationId, room, guest, checkIn, checkOut,
                totalAmount, ReservationStatus.CONFIRMED, payment.getPaymentId());
        reservations.add(reservation);

        persist();
        return reservation;
    }

    /** @return true if an active reservation was found and cancelled */
    boolean cancelReservation(String reservationId) {
        Optional<Reservation> match = reservations.stream()
                .filter(r -> r.getReservationId().equalsIgnoreCase(reservationId))
                .findFirst();
        if (match.isEmpty()) {
            return false;
        }

        Reservation reservation = match.get();
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            return false;
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.getRoom().setAvailable(true);
        persist();
        return true;
    }

    Optional<Reservation> viewReservation(String reservationId) {
        return reservations.stream()
                .filter(r -> r.getReservationId().equalsIgnoreCase(reservationId))
                .findFirst();
    }

    List<Reservation> getAllReservations() {
        return new ArrayList<>(reservations);
    }

    private void persist() {
        storage.saveRooms(rooms);
        storage.saveReservations(reservations);
    }
}

// ======================================================================
// CONSOLE UI
// ======================================================================

/** Console front-end wiring the user up to HotelService. */
class ConsoleApp {
    private final Scanner scanner = new Scanner(System.in);
    private final HotelService hotel;

    ConsoleApp(HotelService hotel) {
        this.hotel = hotel;
    }

    void run() {
        System.out.println("=== Welcome to the Hotel Reservation System ===");
        boolean running = true;
        while (running) {
            printMenu();
            int choice = readInt("Choose an option: ");
            switch (choice) {
                case 1 -> searchRooms();
                case 2 -> bookRoom();
                case 3 -> cancelReservation();
                case 4 -> viewReservation();
                case 5 -> listAllReservations();
                case 6 -> listAllRooms();
                case 0 -> running = false;
                default -> System.out.println("Invalid option, please try again.");
            }
        }
        System.out.println("Thank you for using the Hotel Reservation System!");
    }

    private void printMenu() {
        System.out.println("\n----------------------------------------");
        System.out.println("1. Search available rooms");
        System.out.println("2. Book a room");
        System.out.println("3. Cancel a reservation");
        System.out.println("4. View booking details");
        System.out.println("5. List all reservations");
        System.out.println("6. List all rooms");
        System.out.println("0. Exit");
    }

    private void searchRooms() {
        RoomType type = readRoomTypeOptional();
        List<Room> available = hotel.searchAvailableRooms(type);
        if (available.isEmpty()) {
            System.out.println("No available rooms found.");
            return;
        }
        available.forEach(System.out::println);
    }

    private void bookRoom() {
        int roomNumber = readInt("Room number: ");

        System.out.print("Guest name: ");
        String name = scanner.nextLine().trim();
        System.out.print("Guest email: ");
        String email = scanner.nextLine().trim();
        System.out.print("Guest phone: ");
        String phone = scanner.nextLine().trim();

        LocalDate checkIn = readDate("Check-in date (YYYY-MM-DD): ");
        LocalDate checkOut = readDate("Check-out date (YYYY-MM-DD): ");

        System.out.print("Payment method (CASH/CARD/UPI): ");
        String method = scanner.nextLine().trim();

        try {
            Guest guest = new Guest(name, email, phone);
            Reservation reservation = hotel.bookRoom(roomNumber, guest, checkIn, checkOut, method);
            System.out.println("\nBooking confirmed!");
            System.out.println(reservation);
        } catch (RuntimeException e) {
            System.out.println("Booking failed: " + e.getMessage());
        }
    }

    private void cancelReservation() {
        System.out.print("Reservation ID: ");
        String id = scanner.nextLine().trim();
        boolean cancelled = hotel.cancelReservation(id);
        System.out.println(cancelled
                ? "Reservation cancelled."
                : "Could not cancel (reservation not found, or already cancelled).");
    }

    private void viewReservation() {
        System.out.print("Reservation ID: ");
        String id = scanner.nextLine().trim();
        Optional<Reservation> reservation = hotel.viewReservation(id);
        System.out.println(reservation.map(Reservation::toString).orElse("Reservation not found."));
    }

    private void listAllReservations() {
        List<Reservation> all = hotel.getAllReservations();
        if (all.isEmpty()) {
            System.out.println("No reservations yet.");
            return;
        }
        all.forEach(r -> System.out.println(r + "\n"));
    }

    private void listAllRooms() {
        hotel.getAllRooms().forEach(System.out::println);
    }

    private RoomType readRoomTypeOptional() {
        System.out.print("Filter by type (STANDARD/DELUXE/SUITE, blank for all): ");
        String input = scanner.nextLine().trim();
        if (input.isEmpty()) {
            return null;
        }
        try {
            return RoomType.valueOf(input.toUpperCase());
        } catch (IllegalArgumentException e) {
            System.out.println("Unknown type, showing all rooms instead.");
            return null;
        }
    }

    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid whole number.");
            }
        }
    }

    private LocalDate readDate(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return LocalDate.parse(line);
            } catch (DateTimeParseException e) {
                System.out.println("Please use the format YYYY-MM-DD.");
            }
        }
    }
}
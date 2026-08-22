# Hotel Reservation System

A console-based Hotel Reservation System built in Java. It allows users to search available rooms, book reservations, cancel bookings, and view booking history — with simulated payment processing and CSV file-based data persistence.

## Features

-  Search available rooms by type (Standard / Deluxe / Suite)
-  Book a room with guest details and check-in/check-out dates
-  Simulated payment processing (Cash / Card / UPI)
-  Cancel an existing reservation
-  View details of a specific reservation
-  List all rooms and all reservations
-  Data persists between runs using CSV files (no database required)

## Tech Stack

- **Language:** Java (JDK 17+)
- **Persistence:** Plain CSV files (`rooms.csv`, `reservations.csv`)
- **Interface:** Console-based (Scanner)

## How to Run

```bash
javac HotelReservationSystem.java
java HotelReservationSystem
```

On first run, the system automatically seeds a starter set of rooms and creates a `data/` folder to store CSV files.


## Sample Menu 
1. Search available rooms
2. Book a room
3. Cancel a reservation
4. View booking details
5. List all reservations
6. List all rooms
0. Exit

## Author

Made as part of the CodeAlpha internship task.

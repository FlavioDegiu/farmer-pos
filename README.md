# FarmerPOS

An offline-first Android restaurant billing application designed for real-world restaurant operations and resource-constrained hardware.

## Project overview

FarmerPOS aims to simplify restaurant billing by replacing manual calculations with a fast, tablet-optimized interface and direct thermal receipt printing.

The application is designed to operate entirely within an isolated local network, without requiring an internet connection or external backend services.

## Motivation

This project addresses a real operational need in a restaurant: generating accurate, itemized bills quickly while minimizing hardware costs and counter space.

A secondary engineering goal is to extend the useful life of legacy Android hardware through efficient software design.

## Planned features

- Touchscreen-optimized menu navigation
- Automatic bill calculation
- Local menu and price management
- Direct ESC/POS thermal printing over TCP/IP
- Offline operation
- Local order persistence
- Printer error handling
- Order history and recovery
- Database backup and export

## Technology stack

| Component | Technology |
|---|---|
| Language | Kotlin |
| Platform | Android |
| User interface | Android Views and XML |
| Database | SQLite |
| Networking | TCP/IP sockets |
| Printing protocol | ESC/POS |
| Unit testing | JUnit |

## Hardware target

- Samsung Galaxy Tab 4 10.1
- Android 5.0 — API level 21
- Ethernet ESC/POS thermal receipt printer
- Dedicated, isolated Wi-Fi network

Printer compatibility is pending hardware validation.

## Architecture

The project follows a lightweight layered architecture that separates business logic, presentation, data persistence and printer communication.

The billing engine is designed to remain independent of Android-specific APIs, enabling straightforward JVM unit testing.

## Project status

Early development — initial project setup.

Features listed above represent the planned scope and are not yet fully implemented.

## Disclaimer

FarmerPOS generates non-fiscal restaurant bills. It is not a certified fiscal cash register and does not replace legally required fiscal documents.
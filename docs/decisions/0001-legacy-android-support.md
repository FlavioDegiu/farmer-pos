# ADR 0001 — Support Legacy Android Hardware

## Context

FarmerPOS is intended for real-world restaurant operations using an existing Samsung Galaxy Tab 4 running Android 5.

The device has limited hardware resources and no longer receives operating system security updates.

The application must operate without an internet connection while communicating with a thermal receipt printer over a dedicated local network.

## Considered alternatives

1. Modern Android tablet with Jetpack Compose and Room.
2. Legacy tablet with native Android Views and SQLite.
3. Installation of an unofficial Android ROM.
4. Web application with an external printing service.

## Decision

The project will support Android API level 21 using Kotlin, native Android Views, local SQLite persistence and direct TCP socket communication.

The device will operate on an isolated Wi-Fi network without internet access.

Business logic and printing components will remain independent of Android-specific APIs wherever practical.

## Consequences

### Positive

- Reuse of existing hardware.
- Reduced implementation and deployment costs.
- No external backend or internet dependency.
- Reduced dependency overhead.
- Hardware-independent unit testing.

### Negative

- Limited compatibility with modern Android libraries.
- Additional effort required to maintain backward compatibility.
- Security risks associated with an unsupported operating system.
- Physical device testing is required.

Network isolation reduces exposure but does not eliminate all operating system vulnerabilities.
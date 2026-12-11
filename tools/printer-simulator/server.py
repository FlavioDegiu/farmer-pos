
import argparse
import logging
import socketserver

MAX_JOB_BYTES = 64 * 1024
READ_TIMEOUT_SECONDS = 5

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s | %(levelname)s | %(message)s"
)

logger = logging.getLogger("printer-simulator")


class PrinterHandler(socketserver.BaseRequestHandler):

    def handle(self):
        client_ip, client_port = self.client_address

        logger.info(
            "Connection from %s:%d",
            client_ip,
            client_port
        )

        self.request.settimeout(READ_TIMEOUT_SECONDS)
        payload = bytearray()

        try:
            while True:
                chunk = self.request.recv(4096)

                if not chunk:
                    break

                payload.extend(chunk)

                if len(payload) > MAX_JOB_BYTES:
                    logger.warning("Print job exceeds size limit")
                    return

        except OSError as error:
            logger.warning("Incomplete print job: %s", error)
            return

        logger.info("Received %d bytes", len(payload))

        print("\n--- HEX DUMP ---")
        print(payload.hex(" "))

        print("\n--- RAW PAYLOAD ---")
        print(repr(bytes(payload)))

        print("\n--- END OF PRINT JOB ---\n")


class PrinterServer(socketserver.TCPServer):
    allow_reuse_address = True


def main():
    parser = argparse.ArgumentParser(
        description="RestaurantPOS TCP printer simulator"
    )

    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=9100)

    args = parser.parse_args()

    with PrinterServer(
        (args.host, args.port),
        PrinterHandler
    ) as server:

        logger.info(
            "Listening on %s:%d",
            args.host,
            args.port
        )

        try:
            server.serve_forever()
        except KeyboardInterrupt:
            logger.info("Simulator stopped")


if __name__ == "__main__":
    main()

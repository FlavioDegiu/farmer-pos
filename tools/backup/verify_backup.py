"""Check FarmerPOS backup header, size and SHA-256 trailer without Android."""
import argparse
import hashlib
import hmac
import struct
from pathlib import Path

MAX_BYTES = 128 * 1024 * 1024
HEADERS = {(0x46504F53, 1, 2), (0x46504F53, 2, 3)}


def verify(path: Path) -> None:
    with path.open("rb") as stream:
        size = path.stat().st_size
        if not 60 <= size <= MAX_BYTES:
            raise ValueError("Invalid backup size")
        header = stream.read(12)
        version = struct.unpack(">III", header)
        if version not in HEADERS:
            raise ValueError("Unsupported backup format/schema")
        digest = hashlib.sha256(header)
        remaining = size - 12 - 32
        while remaining:
            chunk = stream.read(min(65536, remaining))
            if not chunk:
                raise ValueError("Truncated backup")
            digest.update(chunk)
            remaining -= len(chunk)
        expected = stream.read(32)
        if len(expected) != 32 or stream.read(1) or not hmac.compare_digest(expected, digest.digest()):
            raise ValueError("Backup checksum mismatch")
    print(f"OK: header v{version[1]} / schema v{version[2]}, SHA-256 verified ({size} bytes)")
    print("Logical rows, relationships and restore compatibility must be verified by FarmerPOS.")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path)
    args = parser.parse_args()
    try:
        verify(args.file)
    except (OSError, ValueError, struct.error) as error:
        parser.exit(1, f"Backup verification failed: {error}\n")


if __name__ == "__main__":
    main()

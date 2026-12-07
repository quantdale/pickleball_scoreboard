"""Read-only whole-flash backup over the lossy Court 1 CH340, and the exact image to expect
after an app-only USB write. Never writes flash.

Spec 04 §8 Mode B only: every esptool call resets the chip into its bootloader, so it needs
fresh USB-only isolation. The COM11 CH340 drops bytes above 115,200 baud and sometimes at it,
so read 256 KiB chunks with retries, split a chunk that keeps failing into 64 KiB pieces,
and accept the assembled file only when the chip's own verify_flash digest matches.
"""

import argparse
import hashlib
import os
import subprocess
import sys
import tempfile
from pathlib import Path

FLASH_BYTES = 0x400000
CHUNK = 0x40000
PIECE = 0x10000
APP_OFFSET = 0x10000
SLOT_BYTES = 0x1F0000
SECTOR = 0x1000
ESPTOOL = Path.home() / ".platformio/packages/tool-esptoolpy/esptool.py"


class BackupError(RuntimeError):
    pass


def esptool_runner(port, baud, esptool=ESPTOOL):
    def run(*args):
        command = [sys.executable, str(esptool), "--chip", "esp32", "--port", port, "--baud", str(baud), *args]
        result = subprocess.run(command, capture_output=True, text=True, check=False, timeout=180)
        return result.returncode, (result.stdout + result.stderr).replace("\r", "\n")
    return run


def read_region(run, offset, size, path, attempts, log):
    for attempt in range(1, attempts + 1):
        path.unlink(missing_ok=True)  # do not accept a previous attempt's file
        code, _ = run("read_flash", hex(offset), hex(size), str(path))
        if code == 0 and path.exists() and path.stat().st_size == size:
            log.append({"offset": offset, "bytes": size, "attempts": attempt})
            return path.read_bytes()
        log.append({"offset": offset, "bytes": size, "attempt": attempt, "exitCode": code})
    return None


def private_path(directory, path, *, fresh=False):
    """The operator names the access-controlled directory; never use a Git tree."""
    directory = directory.resolve(strict=True)
    if not directory.is_dir() or any((p / ".git").exists() for p in (directory, *directory.parents)):
        raise BackupError("Use an approved private directory outside any checkout")
    if path.is_symlink() or path.parent.resolve() != directory:
        raise BackupError("Use a direct, non-symlink path in the approved private directory")
    if fresh and path.exists():
        raise BackupError("Refusing to overwrite an existing recovery file")
    return directory / path.name


def whole_image(path):
    if not path.is_file() or path.stat().st_size != FLASH_BYTES:
        raise BackupError("Whole-chip verification requires exactly 4 MiB")
    with path.open("rb") as stream:
        data = stream.read(FLASH_BYTES + 1)
    if len(data) != FLASH_BYTES:
        raise BackupError("Whole-chip verification requires exactly 4 MiB")
    return data


def verify(run, image_path):
    if not image_path.is_file() or image_path.stat().st_size != FLASH_BYTES:
        raise BackupError("Whole-chip verification requires exactly 4 MiB")
    code, output = run("verify_flash", "--flash_mode", "keep", "--flash_freq", "keep",
                       "--flash_size", "keep", "0", str(image_path))
    return code == 0 and "-- verify OK (digest matched)" in output.splitlines()


def stage(path, image):
    with path.open("xb") as stream:
        stream.write(image)
        stream.flush()
        os.fsync(stream.fileno())


def publish(staged, out):
    # A same-volume hard link atomically publishes proven bytes, without
    # clobbering a name created concurrently. Unsupported filesystems fail closed.
    try:
        os.link(staged, out)
    except FileExistsError as error:
        raise BackupError("Refusing to overwrite an existing recovery file") from error


def backup(run, private_dir, out, attempts=4):
    """Spec 04 §8: stage privately, verify the entire chip, then publish."""
    out = private_path(private_dir, out, fresh=True)
    log, image = [], bytearray()
    try:
        with tempfile.TemporaryDirectory(prefix="flash-staging-", dir=out.parent) as directory:
            staging = Path(directory)
            chunk = staging / "read.bin"
            for offset in range(0, FLASH_BYTES, CHUNK):
                data = read_region(run, offset, CHUNK, chunk, attempts, log)
                if data is None:  # a stubborn chunk: smaller reads lose less to one dropped byte
                    data = b""
                    for piece in range(offset, offset + CHUNK, PIECE):
                        part = read_region(run, piece, PIECE, chunk, attempts + 2, log)
                        if part is None:
                            raise BackupError(f"Flash at {piece:#x} unreadable; no backup written")
                        data += part
                image += data
            candidate = staging / "whole.bin"
            stage(candidate, image)
            if not verify(run, candidate):
                raise BackupError("Assembled backup does not match the chip's verify_flash digest")
            digest = hashlib.sha256(image).hexdigest()
            if hashlib.sha256(whole_image(candidate)).hexdigest() != digest:
                raise BackupError("Staged backup changed during verification")
            publish(candidate, out)
    except (KeyboardInterrupt, subprocess.TimeoutExpired) as error:
        raise BackupError("Backup interrupted; do not use an unverified file") from error
    return {"bytes": len(image), "sha256": digest, "reads": log}


def expected_after(flash, image, offset=APP_OFFSET):
    """esptool erases whole sectors over the image, so the last sector's tail reads 0xFF."""
    if len(flash) != FLASH_BYTES or offset not in (APP_OFFSET, 0x200000) or not 0 < len(image) <= SLOT_BYTES:
        raise BackupError("Backup size, write offset or image size outside the app-slot write")
    end = offset + (len(image) + SECTOR - 1) // SECTOR * SECTOR
    result = bytearray(flash)
    result[offset:end] = image + b"\xff" * (end - offset - len(image))
    return bytes(result)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    for name in ("backup", "verify"):
        command = commands.add_parser(name)
        command.add_argument("--port", required=True)
        command.add_argument("--baud", type=int, default=115200)
        command.add_argument("--confirm-isolated-usb-only", action="store_true")
        command.add_argument("--private-dir", type=Path, required=True)
        command.add_argument("--image" if name == "verify" else "--output", type=Path, required=True)
    expected = commands.add_parser("expected")
    expected.add_argument("--private-dir", type=Path, required=True)
    expected.add_argument("--backup", type=Path, required=True)
    expected.add_argument("--image", type=Path, required=True)
    expected.add_argument("--output", type=Path, required=True)
    args = parser.parse_args(argv)
    if args.command != "expected":
        if not args.confirm_isolated_usb_only:
            parser.error("Each esptool call resets the chip: confirm fresh Mode B isolation")
        if not 0 < args.baud <= 115200:
            parser.error("Use a positive baud rate at or below 115,200")
    try:
        if args.command == "expected":
            out = private_path(args.private_dir, args.output, fresh=True)
            source = whole_image(private_path(args.private_dir, args.backup))
            with args.image.open("rb") as stream:
                data = expected_after(source, stream.read(SLOT_BYTES + 1))
            with tempfile.TemporaryDirectory(prefix="flash-staging-", dir=out.parent) as directory:
                candidate = Path(directory) / "expected.bin"
                stage(candidate, data)
                publish(candidate, out)
            print(f"expected sha256={hashlib.sha256(data).hexdigest()}")
            return 0
        run = esptool_runner(args.port, args.baud)
        if args.command == "verify":
            image = private_path(args.private_dir, args.image)
            data = whole_image(image)
            with tempfile.TemporaryDirectory(prefix="flash-staging-", dir=image.parent) as directory:
                candidate = Path(directory) / "whole.bin"
                stage(candidate, data)
                matched = verify(run, candidate)
            print(f"4 MiB digest matched; sha256={hashlib.sha256(data).hexdigest()}" if matched else "DIGEST MISMATCH")
            return 0 if matched else 1
        report = backup(run, args.private_dir, args.output)
    except BackupError as error:
        print(f"ABORT: {error}")
        return 1
    except (OSError, KeyboardInterrupt, subprocess.TimeoutExpired) as error:
        print(f"ABORT: {type(error).__name__}; whole-chip evidence not established")
        return 1
    print(f"backup {report['bytes']} B sha256={report['sha256']} verified on chip")
    return 0


if __name__ == "__main__":
    sys.exit(main())

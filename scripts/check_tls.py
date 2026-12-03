#!/usr/bin/env python3
"""Cross-check server diagnostics with independently observed OpenSSL session data."""

import argparse
import json
import re
import subprocess


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ca", required=True, help="CA file as seen by the client")
    parser.add_argument("--docker", action="store_true", help="Run the OpenSSL client inside the Compose service")
    parser.add_argument("--pq-cert", action="store_true", help="Check the optional ML-DSA TLS listener")
    args = parser.parse_args()
    client = ["docker", "compose", "exec", "-T", "tls-lab", "openssl"] if args.docker else ["openssl"]

    def exchange(port, group, *, verify_ip="127.0.0.1", trusted=True, version="-tls1_3",
                 path="/diagnostics", signature=None):
        trust = ["-CAfile", args.ca] if trusted else ["-no-CAfile", "-no-CApath", "-no-CAstore"]
        sigalgs = ["-sigalgs", signature] if signature else []
        request = f"GET {path} HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n"
        return subprocess.run(
            [*client, "s_client", "-connect", f"127.0.0.1:{port}", "-verify_ip", verify_ip,
             "-verify_return_error", *trust, "-groups", group, version, "-quiet", "-brief", *sigalgs],
            input=request.encode(), capture_output=True, timeout=12, check=False,
        )

    def assert_handshake(port, group, signature=None):
        result = exchange(port, group, signature=signature)
        diagnostics = result.stderr.decode()
        assert result.returncode == 0, diagnostics
        assert "Verification: OK" in diagnostics, diagnostics
        assert "Protocol version: TLSv1.3" in diagnostics, diagnostics
        observed = re.search(r"(?m)^(?:Negotiated TLS1\.3 group|Peer Temp Key): ([^,\n]+)", diagnostics)
        assert observed and observed[1].casefold() == group.casefold(), diagnostics
        peer_signature = re.search(r"(?m)^Signature type: (.+)$", diagnostics)
        assert peer_signature, diagnostics
        if signature:
            assert peer_signature[1].casefold() == signature.casefold(), diagnostics
        else:
            assert "ecdsa" in peer_signature[1].casefold(), diagnostics
        status, body = result.stdout.split(b"\r\n\r\n", 1)
        assert status.startswith(b"HTTP/1.1 200 OK")
        reported = json.loads(body)
        cipher = next(line.split(": ", 1)[1] for line in diagnostics.splitlines()
                      if line.startswith("Ciphersuite: "))
        assert reported["schema"] == 1
        assert reported["group"].casefold() == group.casefold(), reported
        assert reported["tls"] == "TLSv1.3"
        assert reported["cipher"] == cipher
        print(json.dumps({"port": port, "peer_signature": peer_signature[1], **reported}))

    assert_handshake(8443, "X25519")
    assert_handshake(8444, "X25519MLKEM768")
    if args.pq_cert:
        assert_handshake(8445, "X25519MLKEM768", "mldsa65")
    for failure in (
        exchange(8444, "X25519"),
        exchange(8443, "X25519", trusted=False),
        exchange(8443, "X25519", verify_ip="192.0.2.1"),
        exchange(8443, "X25519", version="-tls1_2"),
    ):
        assert failure.returncode != 0 and b"HTTP/1.1 200" not in failure.stdout, failure
    unknown = exchange(8443, "X25519", path="/other")
    assert unknown.stdout.startswith(b"HTTP/1.1 404")
    print("Rejected: incompatible group, untrusted CA, wrong hostname and TLS 1.2. Unknown route: 404.")


if __name__ == "__main__":
    main()

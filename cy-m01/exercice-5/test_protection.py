from protection import cacher, retrouver
for message in [b"MAHELYNE",b"",bytes(range(256))]:
  assert retrouver(cacher(message,3), 3) == message

secret = cacher(b"BB", 3)
assert secret[0] != secret[1]

assert retrouver(cacher(b"MAHELYNE", 3), 4) != b"MAHELYNE"

print("Tous les tests passent")

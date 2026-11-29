# Security

## Reporting a problem

Please report security problems privately through GitHub: **Security → Advisories → Report a vulnerability** on this
repository. Don't open a public issue for them.

## What Drivekraft does to keep you safe

- Only writes inside its own `Drivekraft/` folder on a drive, and always keeps free space in reserve.
- Treats `.drivekraft` files from other people as untrusted:
  - entries can't escape the world folder (zip-slip protection),
  - unpacking stops before an archive could fill the disk (file count and size limits),
  - the manifest is size-limited,
  - symlinks are never followed when copying, packing, exporting or uploading.
- Only ever opens `.drivekraft` files from a double-click hand-off.
- Server access token: stored owner-only on macOS/Linux, never sent over plain `http://` to internet hosts,
  HTTP redirects are not followed.
- Reference server (`server/DrivekraftServer.java`): 16+ character token, constant-time comparison,
  10 wrong tokens = 10 minute block per address, strict world id validation, upload size cap, names sanitised.
  Run it behind HTTPS when it is reachable from the internet.
- File-type registration only touches the current user's settings and escapes every path it writes.

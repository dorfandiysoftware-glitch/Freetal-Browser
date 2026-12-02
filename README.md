<p align="center"><img src="assets/banner.png" alt="Freetal Browser" width="720"></p>

# Freetal Browser

Freetal is a privacy-focused Android browser built on **GeckoView** (the Firefox engine), not Chromium.
It is a fork of [Petal Browser](https://github.com/shreyagarwal72/petal) by shreyagarwal72, released under
the same **GPL-3.0** license.

> Status: early test builds. Expect rough edges; nothing here is a stable release yet.

## How Freetal differs from Petal

- No AI assistant and no third-party AI API keys (the whole "API & Integrations" area is gone).
- No donation prompts, developer promo screens, website or Telegram links.
- Updates and feedback links point to this repository only.
- Hardened privacy profile is the default. Strict enables full Resist Fingerprinting, so sites always see a light theme (that is part of the protection).
- uBlock Origin and Privacy Badger are installed from addons.mozilla.org on first run.
- Telemetry-style background connections (captive portal checks, pings, prefetch) are switched off.
- Application id `com.dorfandiy.freetal`, so it installs next to Petal rather than over it.

Everything else (hardening profiles, HTTPS-only mode, tracker lists, data clearing on exit, app lock,
media player, QR tools, page translation, cookie-banner rejection, …) comes from Petal.

## Building

Builds run in GitHub Actions (`.github/workflows/android_build.yml`): push a branch or open a pull request and
download the APK from the run's artifacts. Without signing secrets the CI signs with a temporary key, so APKs
from different runs cannot be installed over each other until a fixed signing key is configured.

## License and credits

GPL-3.0, see [LICENSE](LICENSE). Original work copyright its authors; Petal Browser by shreyagarwal72.
Third-party notices: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

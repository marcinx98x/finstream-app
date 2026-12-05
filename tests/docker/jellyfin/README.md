# Jellyfin test volume notes

The compose file mounts `plugin/FinStream` read-only into `/config/plugins/FinStream`.

After first boot:

1. Open http://localhost:8096 and finish the wizard.
2. Create at least one admin user (for RefreshTop10 elevation checks) and optionally a non-admin user.
3. Install/confirm FinStream appears under Dashboard → Plugins.
4. Export credentials via `FINSTREAM_TEST_USER` / `FINSTREAM_TEST_PASSWORD` for `smoke.ps1`.

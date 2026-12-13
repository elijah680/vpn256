# Simple VPN

An Android VPN client plus a one-script server, built on WireGuard. No custom cryptography.

    Phone (this app) --encrypted UDP 51820--> your Ubuntu server --> internet

## Set up
1. Create a small Ubuntu 24.04 server with a static public IP at any cloud provider.
2. In its cloud firewall, allow inbound UDP 51820.
3. Run `sudo bash setup-server.sh` on it, then `sudo cat /etc/wireguard/phone.conf`.
4. Push this repo to GitHub. In **Actions**, open the finished `build-apk` run and download `simple-vpn-apk`.
5. Unzip it, install the APK (allow installs from that source), paste the config and tap **Connect**.
6. Check that an IP lookup site now shows your server's address. "VPN on" alone does not prove the server is reachable.

## Limits
- One device per config.
- Hides your traffic from the local Wi-Fi and internet provider. It does not make you anonymous: the server and websites still see activity.
- The config (with its private key) is kept in app-private storage, not separately encrypted. Never commit it.

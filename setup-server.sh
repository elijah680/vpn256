#!/usr/bin/env bash
# Run as root on a fresh Ubuntu 24.04 server: sudo bash setup-server.sh
set -euo pipefail
apt-get update
apt-get install -y wireguard curl iptables
umask 077
cd /etc/wireguard
if [ -f wg0.conf ]; then echo "Already set up."; exit 0; fi
server_key=$(wg genkey); server_pub=$(echo "$server_key" | wg pubkey)
client_key=$(wg genkey); client_pub=$(echo "$client_key" | wg pubkey)
nic=$(ip route show default | awk '{print $5; exit}')
public_ip=$(curl -4 -fsS https://api.ipify.org)
cat > wg0.conf <<CONF
[Interface]
Address = 10.8.0.1/24
ListenPort = 51820
PrivateKey = $server_key
PostUp = iptables -I INPUT -p udp --dport 51820 -j ACCEPT; iptables -I FORWARD -i %i -j ACCEPT; iptables -I FORWARD -o %i -j ACCEPT; iptables -t nat -A POSTROUTING -o $nic -j MASQUERADE
PostDown = iptables -D INPUT -p udp --dport 51820 -j ACCEPT; iptables -D FORWARD -i %i -j ACCEPT; iptables -D FORWARD -o %i -j ACCEPT; iptables -t nat -D POSTROUTING -o $nic -j MASQUERADE

[Peer]
PublicKey = $client_pub
AllowedIPs = 10.8.0.2/32
CONF
# ::/0 stops IPv6 traffic from leaking around the tunnel.
cat > phone.conf <<CONF
[Interface]
PrivateKey = $client_key
Address = 10.8.0.2/32
DNS = 1.1.1.1

[Peer]
PublicKey = $server_pub
Endpoint = $public_ip:51820
AllowedIPs = 0.0.0.0/0, ::/0
PersistentKeepalive = 25
CONF
echo 'net.ipv4.ip_forward=1' > /etc/sysctl.d/99-wireguard.conf
sysctl --system
systemctl enable --now wg-quick@wg0
echo "Done. Show your phone config with: sudo cat /etc/wireguard/phone.conf"

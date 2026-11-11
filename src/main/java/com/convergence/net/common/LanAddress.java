package com.convergence.net.common;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * OWNER: Rathishan M. (networking).
 * Finds this computer's LAN IPv4 address, so the host can tell the other player what to type.
 *
 * Virtual adapters (Hyper-V / WSL switches, VirtualBox, VMware, Docker, VPN/TAP tunnels) are
 * skipped: Java does not mark them as virtual, and another laptop cannot reach them.
 * The rest are ranked: Wi-Fi first, then wired Ethernet, then other adapters; inside each
 * group 192.168.x.x before 10.x.x.x before 172.16-31.x.x before anything else.
 */
public final class LanAddress {

    private LanAddress() { }

    /** One IPv4 address of one adapter: Java's short name, the adapter description, the address. */
    public record Candidate(String name, String description, String address) { }

    private static final String[] VIRTUAL_HINTS = {
            "hyper-v", "vethernet", "wsl", "virtualbox", "vmware", "vmnet", "docker", "virtual",
            "tap-windows", "tap adapter", "tun", "vpn", "wan miniport", "bluetooth", "loopback"};

    /** All reachable LAN addresses, best first. */
    public static List<String> all() {
        List<Candidate> found = new ArrayList<>();
        try {
            for (NetworkInterface adapter : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!adapter.isUp() || adapter.isLoopback() || adapter.isVirtual()) continue;
                for (InetAddress address : Collections.list(adapter.getInetAddresses())) {
                    if (!(address instanceof Inet4Address) || address.isLinkLocalAddress()) continue;
                    found.add(new Candidate(adapter.getName(), adapter.getDisplayName(),
                            address.getHostAddress()));
                }
            }
        } catch (SocketException e) {
            // no adapter information: return the empty list
        }
        return rank(found);
    }

    /** The best address to show the other player, or 127.0.0.1 if there is no usable network. */
    public static String primary() {
        List<String> addresses = all();
        return addresses.isEmpty() ? "127.0.0.1" : addresses.get(0);
    }

    /** Drops virtual adapters and orders the rest, best first (pure, so it can be unit-tested). */
    public static List<String> rank(List<Candidate> candidates) {
        return candidates.stream()
                .filter(c -> !isVirtual(c))
                .sorted(Comparator.comparingInt(LanAddress::score).reversed())
                .map(Candidate::address)
                .distinct()
                .toList();
    }

    static boolean isVirtual(Candidate c) {
        String label = label(c);
        for (String hint : VIRTUAL_HINTS) if (label.contains(hint)) return true;
        return false;
    }

    static int score(Candidate c) {
        String name = lower(c.name());
        String label = label(c);
        int score = 0;
        if (name.startsWith("wireless") || name.startsWith("wlan") || label.contains("wi-fi")
                || label.contains("wifi") || label.contains("wireless") || label.contains("802.11")) {
            score += 100;
        } else if (name.startsWith("eth") || label.contains("ethernet") || label.contains("gbe")) {
            score += 50;
        }
        String ip = c.address();
        if (ip.startsWith("192.168.")) score += 20;
        else if (ip.startsWith("10.")) score += 10;
        else if (ip.matches("172\\.(1[6-9]|2[0-9]|3[01])\\..*")) score += 5;
        return score;
    }

    private static String label(Candidate c) { return lower(c.name()) + " " + lower(c.description()); }

    private static String lower(String text) { return text == null ? "" : text.toLowerCase(Locale.ROOT); }
}

package com.convergence.net.common;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * OWNER: Rathishan M. (networking).
 * Finds this computer's LAN IPv4 address, so the host can tell the other player what to type.
 */
public final class LanAddress {

    private LanAddress() { }

    /** All usable IPv4 addresses of active network adapters, private LAN addresses first. */
    public static List<String> all() {
        List<String> lan = new ArrayList<>();
        List<String> other = new ArrayList<>();
        try {
            for (NetworkInterface adapter : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!adapter.isUp() || adapter.isLoopback() || adapter.isVirtual()) continue;
                for (InetAddress address : Collections.list(adapter.getInetAddresses())) {
                    if (!(address instanceof Inet4Address) || address.isLinkLocalAddress()) continue;
                    (address.isSiteLocalAddress() ? lan : other).add(address.getHostAddress());
                }
            }
        } catch (SocketException e) {
            // no adapter information: fall through to the empty list
        }
        lan.addAll(other);
        return List.copyOf(lan);
    }

    /** The best address to show the other player, or 127.0.0.1 if there is no network. */
    public static String primary() {
        List<String> addresses = all();
        return addresses.isEmpty() ? "127.0.0.1" : addresses.get(0);
    }
}

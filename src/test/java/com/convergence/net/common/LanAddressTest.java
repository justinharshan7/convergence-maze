package com.convergence.net.common;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LanAddressTest {

    private static LanAddress.Candidate c(String name, String description, String address) {
        return new LanAddress.Candidate(name, description, address);
    }

    @Test public void prefersWifiAndSkipsHyperVWslAndVpnAdapters() {
        // The adapters Java reported on the development laptop, in Java's order.
        List<LanAddress.Candidate> laptop = List.of(
                c("ethernet_32775", "Hyper-V Virtual Ethernet Adapter", "172.19.64.1"),
                c("ethernet_32779", "Hyper-V Virtual Ethernet Adapter #2", "172.28.80.1"),
                c("iftype53_32768", "TAP-Windows Adapter V9", "10.4.2.2"),
                c("wireless_32768", "Intel(R) Wi-Fi 6 AX203", "192.168.1.2"));
        assertEquals(List.of("192.168.1.2"), LanAddress.rank(laptop));
    }

    @Test public void wifiBeatsCableAndCableBeatsUnknownAdapters() {
        List<String> ranked = LanAddress.rank(List.of(
                c("iftype6_1", "Some USB adapter", "192.168.5.9"),
                c("eth0", "Realtek PCIe GbE Family Controller", "192.168.0.10"),
                c("wlan1", "Qualcomm Wireless Network Adapter", "10.0.0.7")));
        assertEquals(List.of("10.0.0.7", "192.168.0.10", "192.168.5.9"), ranked);
    }

    @Test public void privateRangesAreOrderedInsideTheSameKindOfAdapter() {
        List<String> ranked = LanAddress.rank(List.of(
                c("eth1", "Ethernet", "172.20.1.4"),
                c("eth2", "Ethernet", "10.1.1.4"),
                c("eth3", "Ethernet", "192.168.2.4")));
        assertEquals(List.of("192.168.2.4", "10.1.1.4", "172.20.1.4"), ranked);
    }

    @Test public void virtualAdapterNamesAreRecognised() {
        assertTrue(LanAddress.isVirtual(c("eth9", "VirtualBox Host-Only Ethernet Adapter", "192.168.56.1")));
        assertTrue(LanAddress.isVirtual(c("eth8", "VMware Virtual Ethernet Adapter for VMnet8", "192.168.80.1")));
        assertTrue(LanAddress.isVirtual(c("vEthernet (WSL)", "", "172.28.80.1")));
        assertFalse(LanAddress.isVirtual(c("wireless_1", "Intel(R) Wi-Fi 6 AX203", "192.168.1.2")));
        assertTrue(LanAddress.rank(List.of()).isEmpty());
    }

    @Test public void primaryAlwaysGivesAnAddress() {
        String primary = LanAddress.primary();
        assertTrue(primary.matches("\\d+\\.\\d+\\.\\d+\\.\\d+"));
    }
}

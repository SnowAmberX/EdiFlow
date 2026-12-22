package dev.originear;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import dev.originear.FitBudsProtocol.Query;

public final class FitBudsProtocolTest {
    public static void main(String[] args) {
        buildsPlaintextCommands();
        readsFragmentedAndCoalescedFrames();
        rejectsCorruptAndUnrelatedReports();
        readsPanelAndIndividualTouches();
        System.out.println("FitBudsProtocolTest passed");
    }

    private static void buildsPlaintextCommands() {
        expectBytes("AA EC CC 00 00 62", Query.MODE.packet());
        expectBytes("AA EC F2 00 00 88", Query.BATTERY.packet());
        expectBytes("AA EC 08 00 00 9E", Query.SCENE.packet());
        expectBytes("AA EC C1 00 02 1B 01 75", FitBudsProtocol.setMode(1));
        expectBytes("AA EC C1 00 02 1B 02 76", FitBudsProtocol.setMode(2));
        expectBytes("AA EC C1 00 02 1B 03 77", FitBudsProtocol.setMode(3));
        expectBytes("AA EC C1 00 02 1B 04 78", FitBudsProtocol.setMode(4));
        expectBytes("AA EC C1 00 02 1B 05 79", FitBudsProtocol.setMode(5));
        expectBytes("AA EC C1 00 02 1B 06 7A", FitBudsProtocol.setMode(6));
        expectBytes("AA EC C1 00 03 1B 05 03 7D", FitBudsProtocol.setAmbient(-3));
        expectBytes("AA EC C1 00 03 1B 05 09 83", FitBudsProtocol.setAmbient(3));
        expectBytes("AA EC 09 00 01 00 A0", FitBudsProtocol.setScene(0));
        expectBytes("AA EC 09 00 01 02 A2", FitBudsProtocol.setScene(2));
        expectBytes("AA EC D5 00 00 6B", Query.QUALITY.packet());
        expectBytes("AA EC C4 00 01 04 5F", FitBudsProtocol.setQuality(4));
        expectBytes("AA EC F0 00 01 03 8A", Query.LEFT_TRIPLE.packet());
        expectBytes("AA EC F1 00 02 08 09 9A", FitBudsProtocol.setTouch(8, 9));
    }

    private static void readsFragmentedAndCoalescedFrames() {
        FitBudsProtocol.Decoder decoder = new FitBudsProtocol.Decoder();
        List<String> reports = new ArrayList<>();
        feed(decoder, reports, "BB EC CC");
        expectReports(reports);
        feed(decoder, reports, "00 02 1B 06 96 BB EC F2 00 06 03 64 64 00 03 11 7E BB");
        expectReports(reports, "MODE:6/-99", "BATTERY:100/100/-1/3");
        feed(decoder, reports, "EC 08 00 01 01 B1 BB EC F2 00 06 03 00 00 00 03 11 B6");
        feed(decoder, reports, "BB EC CC 00 02 1B 02 92 CC EC 08 00 01 00 C1");
        expectReports(reports, "MODE:6/-99", "BATTERY:100/100/-1/3", "SCENE:1",
                "BATTERY:-1/-1/-1/3", "MODE:2/-99", "SCENE:0");
    }

    private static void rejectsCorruptAndUnrelatedReports() {
        FitBudsProtocol.Decoder decoder = new FitBudsProtocol.Decoder();
        List<String> reports = new ArrayList<>();
        feed(decoder, reports, "FF BB ED CC 00 02 1B 06 97 BB EC F2 FF FF");
        feed(decoder, reports, "BB EC CC 00 02 1B 06 95 BB EC CC 00 02 10 05 8A");
        feed(decoder, reports, "BB EC 09 00 01 01 B2 BB EC C1 00 02 1B 01 86");
        feed(decoder, reports, "BB EC 08 00 01 03 B3 BB EC F2 00 06 03 65 00 00 03 11 1B");
        feedReport(decoder, reports, 0xC4, 4);
        feedReport(decoder, reports, 0xF1, 1, 9);
        feedReport(decoder, reports, 0xF0, 5, 9);
        feedReport(decoder, reports, 0xF0, 1, 10);
        feedReport(decoder, reports, 0xD5, 5);
        expectReports(reports);
        feed(decoder, reports, "BB EC 08 00 01 00 B0 BB EC F2 00 06 03 00 64 00 03 11 1A");
        expectReports(reports, "SCENE:0", "BATTERY:-1/100/-1/3");
    }

    private static void readsPanelAndIndividualTouches() {
        FitBudsProtocol.Decoder decoder = new FitBudsProtocol.Decoder();
        List<String> reports = new ArrayList<>();
        feedReport(decoder, reports, 0xCC, 0x1B, 3);
        feedReport(decoder, reports, 0xCC, 0x1B, 5, 3);
        feedReport(decoder, reports, 0xCC, 0x1B, 5, 9);
        feedReport(decoder, reports, 0xCC, 0x1B, 5, 10);
        feedReport(decoder, reports, 0x08, 2);
        feedReport(decoder, reports, 0x08, 1, 0x84);
        feedReport(decoder, reports, 0xD5, 4);
        feedReport(decoder, reports, 0xF2, 1, 95, 70, 0, 1, 0);
        feedReport(decoder, reports, 0xF2, 2, 0, 60, 78, 2, 0);
        feedReport(decoder, reports, 0xF2, 2, 0, 60, 78, 3, 0);
        feedReport(decoder, reports, 0xF0, 1, 9);
        feedReport(decoder, reports, 0xF0, 8, 3, 0x22);
        feedReport(decoder, reports, 0xF0, 9, 4);
        expectReports(reports, "MODE:3/-99", "MODE:5/-3", "MODE:5/3", "MODE:5/-99",
                "SCENE:2", "SCENE:1", "QUALITY:4", "BATTERY:95/-1/0/1", "BATTERY:-1/60/78/2",
                "BATTERY:-1/60/-1/3", "LEFT_DOUBLE:9", "LEFT_HOLD:3", "RIGHT_HOLD:4");
    }

    private static void feed(FitBudsProtocol.Decoder decoder, List<String> reports, String hex) {
        byte[] bytes = bytes(hex);
        decoder.receive(bytes, bytes.length, report -> record(reports, report));
    }

    private static void feedReport(FitBudsProtocol.Decoder decoder, List<String> reports,
                                   int command, int... payload) {
        byte[] bytes = new byte[payload.length + 6];
        bytes[0] = (byte) 0xBB;
        bytes[1] = (byte) 0xEC;
        bytes[2] = (byte) command;
        bytes[4] = (byte) payload.length;
        for (int i = 0; i < payload.length; i++) {
            bytes[5 + i] = (byte) payload[i];
        }
        for (int i = 0; i < bytes.length - 1; i++) {
            bytes[bytes.length - 1] += bytes[i];
        }
        decoder.receive(bytes, bytes.length, report -> record(reports, report));
    }

    private static void record(List<String> reports, FitBudsProtocol.Report report) {
        String value = report.query.name() + ":" + report.value;
        if (report.query == Query.MODE || report.query == Query.BATTERY) {
            value += "/" + report.secondary;
        }
        if (report.query == Query.BATTERY) {
            value += "/" + report.caseLevel + "/" + report.caseState;
        }
        reports.add(value);
    }

    private static void expectReports(List<String> actual, String... expected) {
        if (!actual.equals(Arrays.asList(expected))) {
            throw new AssertionError("Expected " + Arrays.toString(expected) + ", got " + actual);
        }
    }

    private static void expectBytes(String hex, byte[] actual) {
        if (!Arrays.equals(bytes(hex), actual)) {
            throw new AssertionError("Unexpected command for " + hex + ": " + Arrays.toString(actual));
        }
    }

    private static byte[] bytes(String hex) {
        String[] values = hex.split(" ");
        byte[] bytes = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            bytes[i] = (byte) Integer.parseInt(values[i], 16);
        }
        return bytes;
    }
}
